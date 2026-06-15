package com.tunisianrami.ws;

import java.security.Principal;

/**
 * Identity attached to every STOMP session post-CONNECT. {@link #getName()}
 * returns the player id so Spring's user-destination resolver routes
 * {@code convertAndSendToUser(playerId, ...)} correctly.
 */
public final class StompPrincipal implements Principal {

    private final String playerId;
    private final String roomId;

    public StompPrincipal(String playerId, String roomId) {
        this.playerId = playerId;
        this.roomId = roomId;
    }

    @Override
    public String getName() { return playerId; }

    public String playerId() { return playerId; }
    public String roomId() { return roomId; }
}
