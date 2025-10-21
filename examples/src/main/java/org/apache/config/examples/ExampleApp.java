package org.apache.config.examples;

import org.apache.config.core.ConfigChangeListener;
import org.apache.config.core.ConfigKey;
import org.apache.config.core.ConfigManager;
import org.apache.config.core.DefaultConfigManager;
import org.apache.config.file.FileConfigSource;

import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ExampleApp {
    public static void main(String[] args) throws Exception {
        FileConfigSource fileSrc = new FileConfigSource("file", Paths.get("examples/src/main/resources/config.yaml"));
        ConfigManager manager = new DefaultConfigManager(List.of(fileSrc), null);
        manager.addListener(new ConfigChangeListener() {
            @Override
            public void onConfigChanged(Set<ConfigKey> changedKeys) {
                System.out.println("Config changed: " + changedKeys);
            }
        });

        String appName = manager.getString("app", "default", "name", "unknown");
        Integer timeout = manager.getInt("app", "default", "timeout", 10);
        System.out.println("AppName=" + appName + ", timeout=" + timeout);

        List<String> features = manager.getStringList("app", "default", "features");
        System.out.println("Features=" + features);

        // read nested object
        Map<String, Object> dbConfig = manager.getMap("app", "default", "db");
        System.out.println("DB config=" + dbConfig);

        // Keep running to watch file changes (if you edit the file, it will auto-refresh)
        Thread.sleep(2000L);
        manager.close();
    }
}
