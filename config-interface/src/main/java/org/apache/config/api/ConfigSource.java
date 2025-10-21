package org.apache.config.api;

import org.apache.config.common.ConfigEntry;
import org.apache.config.common.ConfigKey;

import java.io.Closeable;
import java.util.Map;

public interface ConfigSource extends Closeable {
    // Loads all entries from this source. Implementations should not throw on missing optional data, but may throw on fatal IO/parse errors.
    Map<ConfigKey, ConfigEntry> load() throws Exception;

    // A simple name identifying the source (for logging)
    String name();

    @Override
    default void close() {
        // default no-op
    }
}
