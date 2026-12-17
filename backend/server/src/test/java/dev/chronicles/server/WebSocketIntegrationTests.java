package dev.chronicles.server;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class WebSocketIntegrationTests {

    @Test
    void verifiesSecurityAndMessageExchange() throws Exception {

        String token = HexFormat.of()
                .formatHex(SecureRandom.getSeed(32));

        try (var context = new SpringApplicationBuilder(
                ChroniclesApplication.class
        ).run(
                "--server.address=127.0.0.1",
                "--server.port=0",
                "--chronicles.security.local-token=" + token
        )) {
            int port = context.getEnvironment()
                    .getRequiredProperty("local.server.port", Integer.class);

            URI uri = URI.create(
                    "ws://127.0.0.1:" + port + "/api/v1/dev/ws"
            );

            HttpClient client = HttpClient.newHttpClient();

            assertRejected(client, uri, null, 401);
            assertRejected(client, uri, "0".repeat(64), 401);

            assertRejected(
                client,
                URI.create("ws://127.0.0.1:" + port + "/api/v1/ws"),
                token,
                403
            );

            BlockingQueue<String> messages = new LinkedBlockingQueue<>();

            WebSocket socket = client.newWebSocketBuilder()
                    .header("Authorization", "Bearer " + token)
                    .connectTimeout(Duration.ofSeconds(5))
                    .buildAsync(uri, new WebSocket.Listener() {

                        private final StringBuilder buffer =
                                new StringBuilder();

                        @Override
                        public void onOpen(WebSocket webSocket) {
                            webSocket.request(1);
                        }

                        @Override
                        public CompletionStage<?> onText(
                                WebSocket webSocket,
                                CharSequence data,
                                boolean last) {

                            buffer.append(data);

                            if (last) {
                                messages.add(buffer.toString());
                                buffer.setLength(0);
                            }

                            webSocket.request(1);
                            return CompletableFuture.completedFuture(null);
                        }
                    }).get(10, TimeUnit.SECONDS);

            try {
                assertEquals(
                    "{\"type\":\"DEV_CONNECTED\"}",
                    messages.poll(5, TimeUnit.SECONDS)
                );

                socket.sendText("PING", true)
                        .get(5, TimeUnit.SECONDS);

                assertEquals(
                    "{\"type\":\"DEV_PONG\"}",
                    messages.poll(5, TimeUnit.SECONDS)
                );
            } finally {
                socket.abort();
            }
        }
    }

    private void assertRejected(
            HttpClient client,
            URI uri,
            String token,
            int expectedStatus) {

        var builder = client.newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(5));

        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }

        var error = assertThrows(
                CompletionException.class,
                () -> builder.buildAsync(
                    uri, new WebSocket.Listener() {}
                ).orTimeout(10, TimeUnit.SECONDS).join()
        );

        var handshake = assertInstanceOf(
                WebSocketHandshakeException.class,
                error.getCause()
        );

        assertEquals(
                expectedStatus,
                handshake.getResponse().statusCode()
        );
    }
}