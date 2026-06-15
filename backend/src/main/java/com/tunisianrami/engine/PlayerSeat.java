package com.tunisianrami.engine;

import java.util.Objects;

/** Identity assigned at lobby join; immutable through the game. */
public record PlayerSeat(String id, String nickname) {
    public PlayerSeat {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(nickname, "nickname");
    }
}
