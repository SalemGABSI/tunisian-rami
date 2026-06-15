package com.tunisianrami.web;

/**
 * Public view of a player's lobby + game state. Never contains a hand — only its
 * size — so it is safe to broadcast to anyone.
 */
public record PlayerLobbyView(
        String id,
        String nickname,
        int handSize,
        boolean opened,
        int score) {}
