package org.apache.config.jdbc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.NullNode;
import org.apache.config.common.ConfigEntry;
import org.apache.config.common.ConfigKey;
import org.apache.config.api.ConfigSource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class JdbcConfigSource implements ConfigSource {
    private final String name;
    private final String jdbcUrl;
    private final String user;
    private final String pass;
    private final ObjectMapper mapper;
    private final String tableName;

    public JdbcConfigSource(String name, String jdbcUrl, String user, String pass, String tableName, ObjectMapper mapper) {
        this.name = name == null ? "jdbc" : name;
        this.jdbcUrl = Objects.requireNonNull(jdbcUrl);
        this.user = user;
        this.pass = pass;
        this.tableName = tableName == null ? "CONFIG_ENTRIES" : tableName;
        this.mapper = mapper == null ? new ObjectMapper() : mapper;
    }

    @Override
    public Map<ConfigKey, ConfigEntry> load() throws Exception {
        Map<ConfigKey, ConfigEntry> map = new HashMap<>();
        try (Connection conn = open();
             PreparedStatement ps = conn.prepareStatement("SELECT NAMESPACE, GROUP_NAME, KEY_NAME, VALUE_JSON, UPDATED_AT FROM " + tableName);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String ns = rs.getString(1);
                String grp = rs.getString(2);
                String key = rs.getString(3);
                String valueJson = rs.getString(4);
                Timestamp updated = rs.getTimestamp(5);
                JsonNode node = valueJson == null ? NullNode.getInstance() : mapper.readTree(valueJson);
                ConfigKey ck = new ConfigKey(ns, grp, key);
                map.put(ck, new ConfigEntry(ck, node, null, updated == null ? Instant.now() : updated.toInstant()));
            }
        }
        return map;
    }

    protected Connection open() throws SQLException {
        if (user == null && pass == null) {
            return DriverManager.getConnection(jdbcUrl);
        }
        return DriverManager.getConnection(jdbcUrl, user, pass);
    }

    @Override
    public String name() {
        return name;
    }
}
