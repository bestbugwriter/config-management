package org.apache.config.common.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.config.common.ConfigEntry;
import org.apache.config.common.ConfigKey;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

class ConfigFlattenerTest {
    private static final ObjectMapper M = new ObjectMapper();

    @Test
    void testFlattenHierarchical() throws Exception {
        String json = "{\n  \"ns\": { \n    \"grp\": { \n      \"a\": 1, \n      \"b\": true, \n      \"obj\": { \"x\": 1 } \n    } \n  } \n}";
        JsonNode root = M.readTree(json);
        Map<ConfigKey, ConfigEntry> map = ConfigFlattener.flattenHierarchical(root);
        Assertions.assertEquals(3, map.size());
        Assertions.assertTrue(map.containsKey(new ConfigKey("ns","grp","a")));
        Assertions.assertTrue(map.containsKey(new ConfigKey("ns","grp","b")));
        Assertions.assertTrue(map.containsKey(new ConfigKey("ns","grp","obj")));
    }

    @Test
    void testFromPropertiesLike() throws Exception {
        Map<String,String> props = new HashMap<>();
        props.put("ns.grp.str", "hello");
        props.put("ns.grp.num", "123");
        props.put("ns.grp.arr", "[1,2]");
        Map<ConfigKey, ConfigEntry> map = ConfigFlattener.fromPropertiesLike(props, M);
        Assertions.assertEquals(3, map.size());
        Assertions.assertEquals("hello", map.get(new ConfigKey("ns","grp","str")).getValue().asText());
        Assertions.assertEquals(123, map.get(new ConfigKey("ns","grp","num")).getValue().asInt());
        Assertions.assertTrue(map.get(new ConfigKey("ns","grp","arr")).getValue().isArray());
    }
}
