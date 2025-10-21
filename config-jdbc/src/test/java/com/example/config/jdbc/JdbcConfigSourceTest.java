package com.example.config.jdbc;

import com.example.config.core.ConfigManager;
import com.example.config.core.DefaultConfigManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.util.List;

public class JdbcConfigSourceTest {
    private ConfigManager manager;

    @AfterEach
    void tearDown() {
        if (manager != null) manager.close();
    }

    @Test
    void testH2Loading() throws Exception {
        String dbName = "cfgtest";
        EmbeddedH2ConfigSource src = new EmbeddedH2ConfigSource(dbName, null);

        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:" + dbName + ";DB_CLOSE_DELAY=-1");
             PreparedStatement ps = c.prepareStatement("MERGE INTO CONFIG_ENTRIES KEY(NAMESPACE,GROUP_NAME,KEY_NAME) VALUES (?,?,?,?,CURRENT_TIMESTAMP)")) {
            insert(ps, "app","default","name","\"from-db\"");
            insert(ps, "app","default","timeout","30");
            insert(ps, "app","default","enabled","true");
            insert(ps, "app","default","features","[\"x\",\"y\"]");
            insert(ps, "app","default","db","{\"host\":\"localhost\",\"port\":5432}");
        }

        manager = new DefaultConfigManager(List.of(src), null);
        Assertions.assertEquals("from-db", manager.getString("app","default","name", null));
        Assertions.assertEquals(30, manager.getInt("app","default","timeout", 0));
        Assertions.assertEquals(true, manager.getBoolean("app","default","enabled", false));
        Assertions.assertEquals(List.of("x","y"), manager.getStringList("app","default","features"));
        Assertions.assertEquals(5432L, ((Number)manager.getMap("app","default","db").get("port")).longValue());
    }

    private void insert(PreparedStatement ps, String ns, String grp, String key, String json) throws Exception {
        ps.setString(1, ns); ps.setString(2, grp); ps.setString(3, key); ps.setString(4, json); ps.executeUpdate();
    }
}
