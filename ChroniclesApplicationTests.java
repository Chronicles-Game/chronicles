package dev.chronicles.server;

import dev.chronicles.engine.EngineModule;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.context.WebServerApplicationContext;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChroniclesApplicationTests {
    @Test
    void serverCanLoadEngine() throws ClassNotFoundException {
        assertEquals(EngineModule.class, Class.forName("dev.chronicles.engine.EngineModule"));
    }

    @Test
    void healthReturnsUpOverHttp() throws Exception {
        try (var context = SpringApplication.run(ChroniclesApplication.class, "--server.port=0");
             var client = HttpClient.newHttpClient()) {
            int port = ((WebServerApplicationContext) context).getWebServer().getPort();
            var uri = URI.create("http://127.0.0.1:" + port + "/health");
            var request = HttpRequest.newBuilder(uri).GET().build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode());
            assertEquals("UP", response.body());
        }
    }
}
