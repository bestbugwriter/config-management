package org.apache.config.remote;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.config.common.ConfigEntry;
import org.apache.config.common.ConfigKey;
import org.apache.config.api.ConfigSource;
import org.apache.config.common.util.ConfigFlattener;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

public class RemoteConfigSource implements ConfigSource {
    private final String name;
    private final String url;
    private final HttpClient client;
    private final ObjectMapper mapper;

    public RemoteConfigSource(String name, String url, ObjectMapper mapper) {
        this.name = name == null ? "remote" : name;
        this.url = url;
        this.mapper = mapper == null ? new ObjectMapper() : mapper;
        this.client = HttpClient.newHttpClient();
    }

    @Override
    public Map<ConfigKey, ConfigEntry> load() throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).GET().build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) throw new IllegalStateException("Non-200: " + resp.statusCode());
        JsonNode root = mapper.readTree(resp.body());
        Map<ConfigKey, ConfigEntry> map = ConfigFlattener.flattenHierarchical(root);
        Map<ConfigKey, ConfigEntry> stamped = new HashMap<>();
        Instant now = Instant.now();
        for (Map.Entry<ConfigKey, ConfigEntry> e : map.entrySet()) {
            stamped.put(e.getKey(), new ConfigEntry(e.getKey(), e.getValue().getValue(), e.getValue().getType(), now));
        }
        return stamped;
    }

    @Override
    public String name() {
        return name;
    }
}
