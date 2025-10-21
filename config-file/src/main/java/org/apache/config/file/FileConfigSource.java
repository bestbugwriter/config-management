package org.apache.config.file;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.config.common.ConfigEntry;
import org.apache.config.common.ConfigKey;
import org.apache.config.api.WatchableConfigSource;
import org.apache.config.common.util.ConfigFlattener;
import org.apache.config.common.util.JsonUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class FileConfigSource implements WatchableConfigSource {
    private static final Logger log = LoggerFactory.getLogger(FileConfigSource.class);
    private final List<Path> files;
    private final ObjectMapper jsonMapper = JsonUtils.jsonMapper();
    private final ObjectMapper yamlMapper = JsonUtils.yamlMapper();
    private final String name;

    private WatchService watchService;
    private ExecutorService watcherExecutor;
    private Consumer<ChangeEvent> onChange;

    public FileConfigSource(String name, Path... files) {
        this.name = name == null ? "file" : name;
        this.files = new ArrayList<>();
        for (Path f : files) {
            this.files.add(f.toAbsolutePath().normalize());
        }
    }

    @Override
    public Map<ConfigKey, ConfigEntry> load() throws Exception {
        Map<ConfigKey, ConfigEntry> map = new HashMap<>();
        for (Path f : files) {
            if (!Files.exists(f)) continue;
            String fn = f.getFileName().toString().toLowerCase(Locale.ROOT);
            if (fn.endsWith(".yaml") || fn.endsWith(".yml")) {
                try (InputStream in = Files.newInputStream(f)) {
                    JsonNode root = yamlMapper.readTree(in);
                    map.putAll(ConfigFlattener.flattenHierarchical(root));
                }
            } else if (fn.endsWith(".json")) {
                try (InputStream in = Files.newInputStream(f)) {
                    JsonNode root = jsonMapper.readTree(in);
                    map.putAll(ConfigFlattener.flattenHierarchical(root));
                }
            } else if (fn.endsWith(".properties")) {
                Properties props = new Properties();
                try (InputStream in = Files.newInputStream(f)) {
                    props.load(in);
                }
                Map<String, String> m = new HashMap<>();
                for (String k : props.stringPropertyNames()) {
                    m.put(k, props.getProperty(k));
                }
                map.putAll(ConfigFlattener.fromPropertiesLike(m, jsonMapper));
            } else {
                log.warn("Unsupported file format: {}", f);
            }
        }
        // Stamp updatedAt to now for all
        Instant now = Instant.now();
        Map<ConfigKey, ConfigEntry> stamped = new HashMap<>();
        for (Map.Entry<ConfigKey, ConfigEntry> e : map.entrySet()) {
            stamped.put(e.getKey(), new ConfigEntry(e.getKey(), e.getValue().getValue(), e.getValue().getType(), now));
        }
        return stamped;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public void startWatching(Consumer<ChangeEvent> onChange) throws IOException {
        this.onChange = onChange;
        this.watchService = FileSystems.getDefault().newWatchService();
        this.watcherExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "file-config-watcher" );
            t.setDaemon(true);
            return t;
        });
        Set<Path> dirs = new HashSet<>();
        for (Path f : files) {
            Path dir = f.getParent();
            if (dir != null && Files.exists(dir) && dirs.add(dir)) {
                dir.register(watchService, StandardWatchEventKinds.ENTRY_MODIFY, StandardWatchEventKinds.ENTRY_CREATE);
            }
        }
        watcherExecutor.submit(this::watchLoop);
    }

    private void watchLoop() {
        Map<Path, Long> debounce = new HashMap<>();
        while (!Thread.currentThread().isInterrupted()) {
            try {
                WatchKey key = watchService.poll(500, TimeUnit.MILLISECONDS);
                if (key == null) continue;
                Path dir = (Path) key.watchable();
                for (WatchEvent<?> event : key.pollEvents()) {
                    if (event.kind() == StandardWatchEventKinds.OVERFLOW) continue;
                    @SuppressWarnings("unchecked")
                    WatchEvent<Path> ev = (WatchEvent<Path>) event;
                    Path changed = dir.resolve(ev.context()).toAbsolutePath().normalize();
                    if (files.contains(changed)) {
                        long now = System.currentTimeMillis();
                        Long prev = debounce.getOrDefault(changed, 0L);
                        if (now - prev > 200) { // simple debounce
                            debounce.put(changed, now);
                            if (onChange != null) onChange.accept(new ChangeEvent(name()));
                        }
                    }
                }
                key.reset();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                log.warn("Watcher loop error: {}", e.getMessage());
            }
        }
    }

    @Override
    public void stopWatching() throws IOException {
        if (watchService != null) watchService.close();
        if (watcherExecutor != null) watcherExecutor.shutdownNow();
    }

    @Override
    public void close() {
        try { stopWatching(); } catch (Exception ignore) {}
    }
}
