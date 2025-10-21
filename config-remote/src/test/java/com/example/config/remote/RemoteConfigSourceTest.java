package com.example.config.remote;

import com.example.config.core.ConfigManager;
import com.example.config.core.DefaultConfigManager;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.List;

public class RemoteConfigSourceTest {
    private ConfigManager manager;

    @AfterEach
    void tearDown() {
        if (manager != null) manager.close();
    }

    @Test
    void testRemoteLoading() throws Exception {
        HttpServer server = httpServer("/config", "{\"remote\":{\"default\":{\"message\":\"hello\",\"count\":5,\"items\":[1,2,3]}}}");
        int port = server.getAddress().getPort();
        RemoteConfigSource src = new RemoteConfigSource("remote", "http://localhost:" + port + "/config", null);
        manager = new DefaultConfigManager(List.of(src), null);
        Assertions.assertEquals("hello", manager.getString("remote","default","message", null));
        Assertions.assertEquals(5, manager.getInt("remote","default","count", 0));
        Assertions.assertEquals(List.of("1","2","3"), manager.getStringList("remote","default","items"));
        server.stop(0);
    }

    private HttpServer httpServer(String path, String body) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext(path, exchange -> {
            byte[] bytes = body.getBytes();
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        return server;
    }
}
