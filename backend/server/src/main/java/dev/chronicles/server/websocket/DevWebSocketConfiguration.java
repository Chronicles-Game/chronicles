package dev.chronicles.server.websocket;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Configuration(proxyBeanMethods = false)
@EnableWebSocket
public class DevWebSocketConfiguration implements WebSocketConfigurer {

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(new DevHandler(), "/api/v1/dev/ws");
    }

    private static class DevHandler extends TextWebSocketHandler {

        @Override
        public void afterConnectionEstablished(WebSocketSession session)
                throws Exception {

            if (session.getPrincipal() == null) {
                session.close(CloseStatus.POLICY_VIOLATION);
                return;
            }

            session.setTextMessageSizeLimit(1024);

            session.sendMessage(new TextMessage(
                "{\"type\":\"DEV_CONNECTED\"}"
            ));
        }

        @Override
        protected void handleTextMessage(
                WebSocketSession session,
                TextMessage message) throws Exception {

            if ("PING".equals(message.getPayload())) {
                session.sendMessage(new TextMessage(
                    "{\"type\":\"DEV_PONG\"}"
                ));
            } else {
                session.close(CloseStatus.NOT_ACCEPTABLE);
            }
        }
    }
}