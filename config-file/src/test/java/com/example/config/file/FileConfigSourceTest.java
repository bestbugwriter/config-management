package com.example.config.file;

import com.example.config.core.ConfigManager;
import com.example.config.core.DefaultConfigManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class FileConfigSourceTest {
    private ConfigManager manager;

    @AfterEach
    void tearDown() {
        if (manager != null) manager.close();
    }

    @Test
    void testYamlJsonPropertiesLoadingAndHotReload() throws Exception {
        Path yaml = Files.createTempFile("config", ".yaml");
        Path json = Files.createTempFile("config", ".json");
        Path props = Files.createTempFile("config", ".properties");

        Files.writeString(yaml, "app:\n  default:\n    name: test\n    enabled: true\n    list:\n      - a\n      - b\n");
        Files.writeString(json, "{\n  \"db\": { \n    \"default\": { \n      \"port\": 3306, \n      \"hosts\": [\"h1\", \"h2\"] \n    } \n  }\n}");
        Files.writeString(props, "misc.default.value=42\n");

        FileConfigSource src = new FileConfigSource("files", yaml, json, props);
        manager = new DefaultConfigManager(List.of(src), null);

        Assertions.assertEquals("test", manager.getString("app", "default", "name", null));
        Assertions.assertEquals(true, manager.getBoolean("app", "default", "enabled", false));
        Assertions.assertEquals(3306, manager.getInt("db", "default", "port", 0));
        Assertions.assertEquals(42, manager.getInt("misc", "default", "value", 0));
        Assertions.assertEquals(List.of("a","b"), manager.getStringList("app", "default", "list"));
        Assertions.assertEquals(List.of("h1","h2"), manager.getStringList("db", "default", "hosts"));

        // hot reload: update yaml
        Files.writeString(yaml, "app:\n  default:\n    name: changed\n    enabled: false\n");
        // wait for watcher to pick up
        Thread.sleep(600);
        Assertions.assertEquals("changed", manager.getString("app", "default", "name", null));
        Assertions.assertEquals(false, manager.getBoolean("app", "default", "enabled", true));

        // invalid yaml should not break existing values due to fallback/snapshot
        Files.writeString(yaml, "app: : invalid\n");
        Thread.sleep(600);
        // stays as previous good
        Assertions.assertEquals("changed", manager.getString("app", "default", "name", null));
    }
}
