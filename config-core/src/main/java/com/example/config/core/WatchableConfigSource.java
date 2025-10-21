package com.example.config.core;

import java.io.IOException;
import java.util.function.Consumer;

public interface WatchableConfigSource extends ConfigSource {
    // Start watching for changes; call callback when a change is detected and reloading finished.
    void startWatching(Consumer<ChangeEvent> onChange) throws IOException;

    void stopWatching() throws IOException;

    class ChangeEvent {
        private final String sourceName;

        public ChangeEvent(String sourceName) {
            this.sourceName = sourceName;
        }

        public String getSourceName() {
            return sourceName;
        }
    }
}
