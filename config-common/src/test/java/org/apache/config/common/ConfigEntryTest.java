package org.apache.config.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.time.Instant;

class ConfigEntryTest {
    @Test
    void testTypeInference() throws Exception {
        ObjectMapper m = new ObjectMapper();
        ConfigKey key = new ConfigKey("ns","g","k");
        ConfigEntry str = new ConfigEntry(key, m.readTree("\"s\""), null, Instant.now());
        Assertions.assertEquals(ValueType.STRING, str.getType());
        ConfigEntry num = new ConfigEntry(key, m.readTree("123"), null, Instant.now());
        Assertions.assertEquals(ValueType.NUMBER, num.getType());
        ConfigEntry bool = new ConfigEntry(key, m.readTree("true"), null, Instant.now());
        Assertions.assertEquals(ValueType.BOOLEAN, bool.getType());
        ConfigEntry arr = new ConfigEntry(key, m.readTree("[1]"), null, Instant.now());
        Assertions.assertEquals(ValueType.ARRAY, arr.getType());
        ConfigEntry obj = new ConfigEntry(key, m.readTree("{}"), null, Instant.now());
        Assertions.assertEquals(ValueType.OBJECT, obj.getType());
        ConfigEntry nul = new ConfigEntry(key, m.readTree("null"), null, Instant.now());
        Assertions.assertEquals(ValueType.NULL, nul.getType());
    }
}
