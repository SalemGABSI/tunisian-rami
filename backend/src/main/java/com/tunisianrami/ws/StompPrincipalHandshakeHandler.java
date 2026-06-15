package com.tunisianrami.ws;

import com.tunisianrami.web.Room;
import com.tunisianrami.web.RoomNotFoundException;
import com.tunisianrami.web.RoomRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.security.Principal;
import java.util.List;
import java.util.Map;

/**
 * Authenticates the WebSocket handshake itself by validating the {@code token}
 * and {@code roomId} query parameters against the {@link RoomRegistry}.
 *
 * <p>Returning a non-null {@link Principal} here is the reliable way to propagate
 * the player identity to every subsequent STOMP frame: Spring's
 * {@code StompSubProtocolHandler} sources its user from
 * {@code session.getPrincipal()}, which is exactly what
 * {@link #determineUser} returns.
 */
@Component
public class StompPrincipalHandshakeHandler extends DefaultHandshakeHandler {

    private static final Logger log = LoggerFactory.getLogger(StompPrincipalHandshakeHandler.class);

    private final RoomRegistry registry;

    public StompPrincipalHandshakeHandler(RoomRegistry registry) {
        this.registry = registry;
    }

    @Override
    protected Principal determineUser(ServerHttpRequest request,
                                      WebSocketHandler wsHandler,
                                      Map<String, Object> attributes) {
        Map<String, List<String>> params = UriComponentsBuilder
                .fromUri(request.getURI())
                .build()
                .getQueryParams();
        String token = firstValue(params.get("token"));
        String roomId = firstValue(params.get("roomId"));
        if (token == null || roomId == null) {
            log.warn("WS handshake refused: missing token/roomId. uri={}", request.getURI());
            return null;
        }
        Room room;
        try {
            room = registry.get(roomId);
        } catch (RoomNotFoundException ex) {
            log.warn("WS handshake refused: unknown room {}", roomId);
            return null;
        }
        String playerId = room.playerIdForToken(token);
        if (playerId == null) {
            log.warn("WS handshake refused: bad token for room {}", roomId);
            return null;
        }
        log.info("WS handshake authenticated playerId={} roomId={}", playerId, roomId);
        return new StompPrincipal(playerId, roomId);
    }

    private static String firstValue(List<String> values) {
        return values == null || values.isEmpty() ? null : values.get(0);
    }
}
