package com.tunisianrami.ws;

import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.stereotype.Component;

/**
 * Placeholder kept for backwards compatibility with the existing {@link WebSocketConfig}
 * wiring. Actual authentication now happens during the WebSocket handshake in
 * {@link StompPrincipalHandshakeHandler}, which is more reliable across Spring
 * message-construction paths.
 */
@Component
public class StompAuthInterceptor implements ChannelInterceptor {
}
