package org.apache.config.common;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.Objects;

public final class ConfigEntry {
    private final ConfigKey key;
    private final JsonNode value;
    private final ValueType type;
    private final Instant updatedAt;

    public ConfigEntry(ConfigKey key, JsonNode value, ValueType type, Instant updatedAt) {
        this.key = Objects.requireNonNull(key);
        this.value = value; // can be null
        this.type = type == null && value != null ? inferType(value) : type;
        this.updatedAt = updatedAt == null ? Instant.now() : updatedAt;
    }

    public ConfigKey getKey() {
        return key;
    }

    public JsonNode getValue() {
        return value;
    }

    public ValueType getType() {
        return type;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    private static ValueType inferType(JsonNode node) {
        if (node == null || node.isNull()) return ValueType.NULL;
        if (node.isTextual()) return ValueType.STRING;
        if (node.isBoolean()) return ValueType.BOOLEAN;
        if (node.isArray()) return ValueType.ARRAY;
        if (node.isObject()) return ValueType.OBJECT;
        if (node.isNumber()) return ValueType.NUMBER;
        return ValueType.STRING;
    }
}
