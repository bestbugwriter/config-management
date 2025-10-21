package org.apache.config.core;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.config.api.ConfigChangeListener;
import org.apache.config.api.ConfigSource;
import org.apache.config.common.ConfigEntry;
import org.apache.config.common.ConfigKey;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

class DefaultConfigManagerTest {

    private static final ObjectMapper M = new ObjectMapper();

    static class InMemorySource implements ConfigSource {
        private final String name;
        private Map<ConfigKey, ConfigEntry> data = new LinkedHashMap<>();
        private boolean fail;

        InMemorySource(String name) { this.name = name; }

        public InMemorySource put(String ns, String grp, String key, String json) throws Exception {
            JsonNode node = json == null ? M.nullNode() : M.readTree(json);
            ConfigKey ck = new ConfigKey(ns, grp, key);
            data.put(ck, new ConfigEntry(ck, node, null, Instant.now()));
            return this;
        }

        public void setFail(boolean fail) { this.fail = fail; }

        @Override
        public Map<ConfigKey, ConfigEntry> load() throws Exception {
            if (fail) throw new IllegalStateException("fail requested");
            return new LinkedHashMap<>(data);
        }

        @Override
        public String name() { return name; }
    }

    @Test
    void testBasicGettersAndObjectMapping() throws Exception {
        InMemorySource s = new InMemorySource("mem");
        s.put("app","default","name","\"demo\"")
         .put("app","default","timeout","30")
         .put("app","default","pi","3.14")
         .put("app","default","enabled","true")
         .put("app","default","features","[\"a\",\"b\"]")
         .put("app","default","db","{\"host\":\"h\",\"port\":5432}");

        DefaultConfigManager mgr = new DefaultConfigManager(List.of(s), M);
        Assertions.assertEquals("demo", mgr.getString("app","default","name", null));
        Assertions.assertEquals(30, mgr.getInt("app","default","timeout", 0));
        Assertions.assertEquals(true, mgr.getBoolean("app","default","enabled", false));
        Assertions.assertEquals(3.14, mgr.getDouble("app","default","pi", 0.0));
        List<String> features = mgr.getStringList("app","default","features");
        Assertions.assertEquals(List.of("a","b"), features);
        Map<String, Object> db = mgr.getMap("app","default","db");
        Assertions.assertEquals("h", db.get("host"));

        class DB { public String host; public int port; }
        DB dbObj = mgr.getObject("app","default","db", DB.class, null);
        Assertions.assertNotNull(dbObj);
        Assertions.assertEquals("h", dbObj.host);
        Assertions.assertEquals(5432, dbObj.port);

        Optional<String> opt = mgr.getString("app","default","name");
        Assertions.assertTrue(opt.isPresent());
        Assertions.assertEquals("demo", opt.get());

        List<Integer> nums = mgr.getList("app","default","features", new TypeReference<List<Integer>>(){});
        Assertions.assertEquals(Collections.emptyList(), nums); // wrong types return empty
    }

    @Test
    void testMergingOrderAndListenersAndFallback() throws Exception {
        InMemorySource s1 = new InMemorySource("s1");
        InMemorySource s2 = new InMemorySource("s2");
        s1.put("ns","g","k","1");
        s2.put("ns","g","k","2");
        AtomicInteger changes = new AtomicInteger();

        DefaultConfigManager mgr = new DefaultConfigManager(List.of(s1, s2), M);
        mgr.addListener(new ConfigChangeListener() {
            @Override public void onConfigChanged(Set<ConfigKey> changedKeys) { changes.incrementAndGet(); }
        });
        Assertions.assertEquals(2, mgr.getInt("ns","g","k", 0));

        // change s1 only; since s2 overrides, value stays 2; diff detection may mark changed keys, but value remains
        s1.put("ns","g","k","3");
        mgr.refresh();
        Assertions.assertEquals(2, mgr.getInt("ns","g","k", 0));

        // now make s2 fail; fallback should keep last good snapshot and value remains 2
        s2.setFail(true);
        mgr.refresh();
        Assertions.assertEquals(2, mgr.getInt("ns","g","k", 0));
        Assertions.assertTrue(changes.get() >= 1);
    }
}
