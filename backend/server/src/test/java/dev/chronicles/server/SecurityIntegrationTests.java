package dev.chronicles.server;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.context.WebServerApplicationContext;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.SecureRandom;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class SecurityIntegrationTests {

    @Test
    void foundationAccessRulesOverHttp() throws Exception {
        var token = HexFormat.of().formatHex(new SecureRandom().generateSeed(32));
        try (var context = SpringApplication.run(ChroniclesApplication.class,
                "--server.port=0", "--chronicles.security.local-token=" + token);
             var client = HttpClient.newHttpClient()) {
            int port = ((WebServerApplicationContext) context).getWebServer().getPort();

            var health = get(client, port, "/api/v1/health", null);
            assertEquals(200, health.statusCode());
            assertTrue(health.body().contains("\"status\":\"UP\""));
            assertTrue(health.body().contains("\"apiVersion\":1"));

            var missing = get(client, port, "/api/v1/dev/security-check", null);
            assertEquals(401, missing.statusCode());
            assertTrue(missing.body().contains("\"code\":\"AUTH_REQUIRED\""));
            assertTrue(missing.body().contains("\"requestId\""));
            assertEquals("Bearer", missing.headers().firstValue("WWW-Authenticate").orElseThrow());

            String wrong = (token.startsWith("0") ? "1" : "0") + token.substring(1);
            assertEquals(401, get(client, port, "/api/v1/dev/security-check", wrong).statusCode());
            assertEquals(401, get(client, port, "/api/v1/dev/security-check", "invalid").statusCode());

            var authorized = get(client, port, "/api/v1/dev/security-check", token);
            assertEquals(200, authorized.statusCode());
            assertTrue(authorized.body().contains("\"authenticated\":true"));
            assertTrue(authorized.headers().allValues("Set-Cookie").isEmpty());
            assertFalse(authorized.body().contains(token));

            var forbidden = get(client, port, "/api/v1/campaigns", token);
            assertEquals(403, forbidden.statusCode());
            assertTrue(forbidden.body().contains("\"code\":\"ACCESS_DENIED\""));
            assertEquals(401, get(client, port, "/api/v1/campaigns", null).statusCode());
            assertEquals(403, get(client, port, "/api/v1/ws", token).statusCode());
            assertEquals(403, get(client, port, "/unknown", token).statusCode());

            var post = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/dev/security-check"))
                    .header("Authorization", "Bearer " + token)
                    .POST(HttpRequest.BodyPublishers.noBody()).build();
            assertEquals(403, client.send(post, HttpResponse.BodyHandlers.ofString()).statusCode());
        }
    }

    @Test
    void missingConfiguredTokenFailsClosed() throws Exception {
        try (var context = SpringApplication.run(ChroniclesApplication.class,
                "--server.port=0", "--chronicles.security.local-token=");
             var client = HttpClient.newHttpClient()) {
            int port = ((WebServerApplicationContext) context).getWebServer().getPort();
            String arbitrary = HexFormat.of().formatHex(new SecureRandom().generateSeed(32));
            assertEquals(200, get(client, port, "/api/v1/health", null).statusCode());
            assertEquals(401, get(client, port, "/api/v1/dev/security-check", arbitrary).statusCode());
        }
    }

    private HttpResponse<String> get(HttpClient client, int port, String path, String token)
            throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return client.send(builder.GET().build(), HttpResponse.BodyHandlers.ofString());
    }
}
