package com.tunisianrami.ws;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP over WebSocket configuration.
 *
 * <ul>
 *   <li>Client connects to {@code /ws} (SockJS fallback enabled).</li>
 *   <li>Client → server destinations: {@code /app/...}.</li>
 *   <li>Public broadcasts: {@code /topic/room/{id}/state}.</li>
 *   <li>Per-user queues: {@code /user/queue/hand}, {@code /user/queue/error},
 *       {@code /user/queue/state} (for reconnection).</li>
 * </ul>
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final StompPrincipalHandshakeHandler handshakeHandler;

    public WebSocketConfig(StompPrincipalHandshakeHandler handshakeHandler) {
        this.handshakeHandler = handshakeHandler;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic", "/queue");
        config.setApplicationDestinationPrefixes("/app");
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Native WebSocket endpoint at /ws. Token + roomId are validated at
        // handshake time by {@link StompPrincipalHandshakeHandler}; the returned
        // Principal is stored on the WS session and surfaces on every STOMP
        // frame's {@code user} header.
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .setHandshakeHandler(handshakeHandler);
    }
}
