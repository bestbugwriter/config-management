package com.example.config.core;

import java.util.Set;

public interface ConfigChangeListener {
    // Called when configuration has changed successfully; changedKeys may be empty if unknown granularity
    void onConfigChanged(Set<ConfigKey> changedKeys);

    // Called when a refresh attempt failed; lastGoodSnapshot still active
    default void onRefreshFailed(Throwable error) {
    }
}
