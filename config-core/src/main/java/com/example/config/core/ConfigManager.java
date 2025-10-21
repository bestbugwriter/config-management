package com.example.config.core;

import com.fasterxml.jackson.core.type.TypeReference;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ConfigManager {
    // reload configuration from all sources
    void refresh();

    // retrieve by namespace/group/key with defaults
    String getString(String namespace, String group, String key, String defaultValue);
    Integer getInt(String namespace, String group, String key, Integer defaultValue);
    Long getLong(String namespace, String group, String key, Long defaultValue);
    Boolean getBoolean(String namespace, String group, String key, Boolean defaultValue);
    Double getDouble(String namespace, String group, String key, Double defaultValue);

    // Object and collections using Jackson
    <T> T getObject(String namespace, String group, String key, Class<T> type, T defaultValue);
    <T> T getObject(String namespace, String group, String key, TypeReference<T> type, T defaultValue);

    List<String> getStringList(String namespace, String group, String key);
    <T> List<T> getList(String namespace, String group, String key, Class<T> type);
    <T> List<T> getList(String namespace, String group, String key, TypeReference<List<T>> type);

    Map<String, Object> getMap(String namespace, String group, String key);

    Optional<String> getString(String namespace, String group, String key);

    void addListener(ConfigChangeListener listener);
    void removeListener(ConfigChangeListener listener);

    // Close underlying resources if any
    void close();
}
