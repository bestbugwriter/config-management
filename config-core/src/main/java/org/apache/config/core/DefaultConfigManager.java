package org.apache.config.core;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import org.apache.config.api.ConfigChangeListener;
import org.apache.config.api.ConfigManager;
import org.apache.config.api.ConfigSource;
import org.apache.config.api.WatchableConfigSource;
import org.apache.config.common.ConfigEntry;
import org.apache.config.common.ConfigKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

public class DefaultConfigManager implements ConfigManager {
    private static final Logger log = LoggerFactory.getLogger(DefaultConfigManager.class);

    private final List<ConfigSource> sources;
    private final ObjectMapper mapper;
    private final List<ConfigChangeListener> listeners = new CopyOnWriteArrayList<>();

    // Per-source last successful snapshot
    private final Map<String, Map<ConfigKey, ConfigEntry>> perSourceSnapshot = new HashMap<>();

    // Global combined snapshot
    private final AtomicReference<Map<ConfigKey, ConfigEntry>> combinedSnapshot = new AtomicReference<>(Collections.emptyMap());

    public DefaultConfigManager(List<ConfigSource> sources, ObjectMapper mapper) {
        this.sources = new ArrayList<>(Objects.requireNonNull(sources));
        this.mapper = mapper == null ? new ObjectMapper() : mapper;
        // initial load
        refresh();
        // subscribe to watchable sources
        for (ConfigSource src : sources) {
            if (src instanceof WatchableConfigSource) {
                try {
                    ((WatchableConfigSource) src).startWatching(evt -> {
                        log.info("Change detected from source: {}", evt.getSourceName());
                        refresh();
                    });
                } catch (Exception e) {
                    log.warn("Failed to start watching source {}: {}", src.name(), e.getMessage());
                }
            }
        }
    }

    @Override
    public void refresh() {
        boolean anyChange = false;
        Map<String, Map<ConfigKey, ConfigEntry>> newPerSource = new HashMap<>(perSourceSnapshot);
        for (ConfigSource src : sources) {
            try {
                Map<ConfigKey, ConfigEntry> loaded = src.load();
                if (loaded != null) {
                    newPerSource.put(src.name(), loaded);
                    anyChange = true; // could diff, but assume changed
                }
            } catch (Exception e) {
                log.error("Failed to load source {}: {}. Using last good snapshot for this source.", src.name(), e.getMessage());
                // keep previous snapshot for this source
            }
        }
        if (anyChange) {
            Map<ConfigKey, ConfigEntry> merged = merge(newPerSource);
            Map<ConfigKey, ConfigEntry> prev = combinedSnapshot.getAndSet(merged);
            perSourceSnapshot.clear();
            perSourceSnapshot.putAll(newPerSource);
            Set<ConfigKey> changed = diffKeys(prev, merged);
            notifyChanged(changed);
        }
    }

    private Map<ConfigKey, ConfigEntry> merge(Map<String, Map<ConfigKey, ConfigEntry>> perSource) {
        // Later sources override earlier ones based on the order in 'sources'
        Map<ConfigKey, ConfigEntry> result = new LinkedHashMap<>();
        for (ConfigSource src : sources) {
            Map<ConfigKey, ConfigEntry> m = perSource.get(src.name());
            if (m != null) {
                result.putAll(m);
            }
        }
        return Collections.unmodifiableMap(result);
    }

    private Set<ConfigKey> diffKeys(Map<ConfigKey, ConfigEntry> oldMap, Map<ConfigKey, ConfigEntry> newMap) {
        Set<ConfigKey> keys = new HashSet<>();
        if (oldMap == null) oldMap = Collections.emptyMap();
        for (ConfigKey k : newMap.keySet()) {
            if (!Objects.equals(newMap.get(k), oldMap.get(k))) {
                keys.add(k);
            }
        }
        for (ConfigKey k : oldMap.keySet()) {
            if (!newMap.containsKey(k)) keys.add(k);
        }
        return keys;
    }

    private JsonNode findNode(String namespace, String group, String key) {
        ConfigKey ck = new ConfigKey(namespace, group, key);
        ConfigEntry entry = combinedSnapshot.get().get(ck);
        return entry == null ? MissingNode.getInstance() : entry.getValue();
    }

    @Override
    public String getString(String namespace, String group, String key, String defaultValue) {
        JsonNode node = findNode(namespace, group, key);
        if (node.isMissingNode() || node.isNull()) return defaultValue;
        if (node.isTextual()) return node.asText();
        return node.toString();
    }

    @Override
    public Integer getInt(String namespace, String group, String key, Integer defaultValue) {
        JsonNode node = findNode(namespace, group, key);
        return node.isMissingNode() || node.isNull() ? defaultValue : node.asInt(defaultValue);
    }

    @Override
    public Long getLong(String namespace, String group, String key, Long defaultValue) {
        JsonNode node = findNode(namespace, group, key);
        return node.isMissingNode() || node.isNull() ? defaultValue : node.asLong(defaultValue);
    }

    @Override
    public Boolean getBoolean(String namespace, String group, String key, Boolean defaultValue) {
        JsonNode node = findNode(namespace, group, key);
        return node.isMissingNode() || node.isNull() ? defaultValue : node.asBoolean(defaultValue);
    }

    @Override
    public Double getDouble(String namespace, String group, String key, Double defaultValue) {
        JsonNode node = findNode(namespace, group, key);
        if (node.isMissingNode() || node.isNull()) return defaultValue;
        return node.isNumber() ? node.doubleValue() : defaultValue;
    }

    @Override
    public <T> T getObject(String namespace, String group, String key, Class<T> type, T defaultValue) {
        JsonNode node = findNode(namespace, group, key);
        if (node.isMissingNode() || node.isNull()) return defaultValue;
        try {
            return mapper.treeToValue(node, type);
        } catch (JsonProcessingException e) {
            return defaultValue;
        }
    }

    @Override
    public <T> T getObject(String namespace, String group, String key, TypeReference<T> type, T defaultValue) {
        JsonNode node = findNode(namespace, group, key);
        if (node.isMissingNode() || node.isNull()) return defaultValue;
        try {
            return mapper.convertValue(node, type);
        } catch (IllegalArgumentException e) {
            return defaultValue;
        }
    }

    @Override
    public List<String> getStringList(String namespace, String group, String key) {
        JsonNode node = findNode(namespace, group, key);
        if (!node.isArray()) return Collections.emptyList();
        List<String> list = new ArrayList<>();
        node.forEach(n -> list.add(n.isTextual() ? n.asText() : n.toString()));
        return list;
    }

    @Override
    public <T> List<T> getList(String namespace, String group, String key, Class<T> type) {
        JsonNode node = findNode(namespace, group, key);
        if (!node.isArray()) return Collections.emptyList();
        return toList(node, n -> mapper.convertValue(n, type));
    }

    @Override
    public <T> List<T> getList(String namespace, String group, String key, TypeReference<List<T>> type) {
        JsonNode node = findNode(namespace, group, key);
        if (node.isMissingNode() || node.isNull()) return Collections.emptyList();
        try {
            return mapper.convertValue(node, type);
        } catch (IllegalArgumentException e) {
            return Collections.emptyList();
        }
    }

    @Override
    public Map<String, Object> getMap(String namespace, String group, String key) {
        JsonNode node = findNode(namespace, group, key);
        if (!node.isObject()) return Collections.emptyMap();
        return mapper.convertValue(node, new TypeReference<Map<String, Object>>(){});
    }

    @Override
    public Optional<String> getString(String namespace, String group, String key) {
        JsonNode node = findNode(namespace, group, key);
        if (node.isMissingNode() || node.isNull()) return Optional.empty();
        return Optional.of(node.isTextual() ? node.asText() : node.toString());
    }

    @Override
    public void addListener(ConfigChangeListener listener) {
        listeners.add(listener);
    }

    @Override
    public void removeListener(ConfigChangeListener listener) {
        listeners.remove(listener);
    }

    private void notifyChanged(Set<ConfigKey> changedKeys) {
        for (ConfigChangeListener listener : listeners) {
            try {
                listener.onConfigChanged(Collections.unmodifiableSet(changedKeys));
            } catch (Exception e) {
                log.warn("ConfigChangeListener threw exception: {}", e.getMessage());
            }
        }
    }

    private <T> List<T> toList(JsonNode arrayNode, Function<JsonNode, T> mapperFn) {
        List<T> list = new ArrayList<>();
        arrayNode.forEach(n -> list.add(mapperFn.apply(n)));
        return list;
    }

    @Override
    public void close() {
        for (ConfigSource src : sources) {
            try { src.close(); } catch (Exception ignore) {}
            if (src instanceof WatchableConfigSource) {
                try { ((WatchableConfigSource) src).stopWatching(); } catch (Exception ignore) {}
            }
        }
    }

    public Map<ConfigKey, ConfigEntry> snapshot() {
        return combinedSnapshot.get();
    }
}
