package com.tunisianrami.ws;

import com.tunisianrami.engine.PlayerState;

/** Public per-player state. Never includes hand contents — only count. */
public record PlayerPublicView(
        String id,
        String nickname,
        int handSize,
        boolean opened,
        int score,
        int roundsWon) {

    public static PlayerPublicView from(PlayerState ps) {
        return new PlayerPublicView(
                ps.id(),
                ps.nickname(),
                ps.handSize(),
                ps.opened(),
                ps.score(),
                ps.roundsWon());
    }
}
