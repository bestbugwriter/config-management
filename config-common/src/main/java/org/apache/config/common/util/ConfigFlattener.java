package org.apache.config.common.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.NullNode;
import org.apache.config.common.ConfigEntry;
import org.apache.config.common.ConfigKey;
import org.apache.config.common.ValueType;

import java.time.Instant;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class ConfigFlattener {
    private ConfigFlattener() {}

    public static Map<ConfigKey, ConfigEntry> flattenHierarchical(JsonNode root) {
        Map<ConfigKey, ConfigEntry> map = new HashMap<>();
        if (root == null || root.isNull()) return map;
        if (!root.isObject()) {
            // treat as default.default single value under key "value"
            map.put(new ConfigKey("default", "default", "value"), new ConfigEntry(new ConfigKey("default", "default", "value"), root, null, Instant.now()));
            return map;
        }
        Iterator<Map.Entry<String, JsonNode>> nsFields = root.fields();
        while (nsFields.hasNext()) {
            Map.Entry<String, JsonNode> ns = nsFields.next();
            String namespace = ns.getKey();
            JsonNode groupObj = ns.getValue();
            if (!groupObj.isObject()) continue;
            Iterator<Map.Entry<String, JsonNode>> grpFields = groupObj.fields();
            while (grpFields.hasNext()) {
                Map.Entry<String, JsonNode> grp = grpFields.next();
                String group = grp.getKey();
                JsonNode keys = grp.getValue();
                if (keys.isObject()) {
                    Iterator<Map.Entry<String, JsonNode>> keyFields = keys.fields();
                    while (keyFields.hasNext()) {
                        Map.Entry<String, JsonNode> kv = keyFields.next();
                        ConfigKey ck = new ConfigKey(namespace, group, kv.getKey());
                        map.put(ck, new ConfigEntry(ck, kv.getValue(), null, Instant.now()));
                    }
                } else {
                    // if group is a leaf, store as special key "group"
                    ConfigKey ck = new ConfigKey(namespace, "default", group);
                    map.put(ck, new ConfigEntry(ck, keys, null, Instant.now()));
                }
            }
        }
        return map;
    }

    public static Map<ConfigKey, ConfigEntry> fromPropertiesLike(Map<String, String> props, ObjectMapper mapper) {
        Map<ConfigKey, ConfigEntry> map = new HashMap<>();
        for (Map.Entry<String, String> e : props.entrySet()) {
            String k = e.getKey();
            String v = e.getValue();
            String[] parts = k.split("\\.", 3);
            String ns = parts.length > 0 ? parts[0] : "default";
            String grp = parts.length > 1 ? parts[1] : "default";
            String key = parts.length > 2 ? parts[2] : (parts.length == 1 ? parts[0] : "value");
            JsonNode node = parseScalarOrJson(v, mapper);
            ConfigKey ck = new ConfigKey(ns, grp, key);
            map.put(ck, new ConfigEntry(ck, node, ValueType.STRING, Instant.now()));
        }
        return map;
    }

    private static JsonNode parseScalarOrJson(String value, ObjectMapper mapper) {
        if (value == null) return NullNode.getInstance();
        String trimmed = value.trim();
        try {
            if ((trimmed.startsWith("{") && trimmed.endsWith("}")) ||
                (trimmed.startsWith("[") && trimmed.endsWith("]")) ||
                "true".equalsIgnoreCase(trimmed) || "false".equalsIgnoreCase(trimmed) ||
                trimmed.matches("-?\\d+(\\.\\d+)?")) {
                return mapper.readTree(trimmed);
            }
        } catch (Exception ignored) {}
        return JsonNodeFactory.instance.textNode(value);
    }
}
