package org.apache.config.common;

import java.util.Objects;

public final class ConfigKey {
    private final String namespace;
    private final String group;
    private final String key;

    public ConfigKey(String namespace, String group, String key) {
        this.namespace = namespace == null ? "default" : namespace;
        this.group = group == null ? "default" : group;
        this.key = Objects.requireNonNull(key, "key");
    }

    public String getNamespace() {
        return namespace;
    }

    public String getGroup() {
        return group;
    }

    public String getKey() {
        return key;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ConfigKey)) return false;
        ConfigKey that = (ConfigKey) o;
        return Objects.equals(namespace, that.namespace) &&
                Objects.equals(group, that.group) &&
                Objects.equals(key, that.key);
    }

    @Override
    public int hashCode() {
        return Objects.hash(namespace, group, key);
    }

    @Override
    public String toString() {
        return namespace + ":" + group + ":" + key;
    }
}
