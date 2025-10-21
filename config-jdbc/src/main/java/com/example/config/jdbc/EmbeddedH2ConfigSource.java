package com.example.config.jdbc;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class EmbeddedH2ConfigSource extends JdbcConfigSource {
    private final String url;
    public EmbeddedH2ConfigSource(String dbName, ObjectMapper mapper) {
        super("h2-embedded", "jdbc:h2:mem:" + (dbName == null ? "config" : dbName) + ";DB_CLOSE_DELAY=-1", null, null, "CONFIG_ENTRIES", mapper);
        this.url = "jdbc:h2:mem:" + (dbName == null ? "config" : dbName) + ";DB_CLOSE_DELAY=-1";
        tryInit();
    }

    private void tryInit() {
        try (Connection c = DriverManager.getConnection(url);
             Statement st = c.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS CONFIG_ENTRIES (" +
                    "NAMESPACE VARCHAR(128) NOT NULL, " +
                    "GROUP_NAME VARCHAR(128) NOT NULL, " +
                    "KEY_NAME VARCHAR(256) NOT NULL, " +
                    "VALUE_JSON CLOB, " +
                    "UPDATED_AT TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
                    "PRIMARY KEY (NAMESPACE, GROUP_NAME, KEY_NAME))");
        } catch (SQLException ignore) { }
    }
}
