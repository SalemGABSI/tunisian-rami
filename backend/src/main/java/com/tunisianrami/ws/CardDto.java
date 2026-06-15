package com.tunisianrami.ws;

import com.tunisianrami.engine.Card;

/** Serializable mirror of {@link Card} for STOMP / JSON delivery. */
public record CardDto(String id, String rank, String suit, boolean joker) {

    public static CardDto from(Card c) {
        if (c == null) return null;
        return new CardDto(
                c.id(),
                c.rank() == null ? null : c.rank().name(),
                c.suit() == null ? null : c.suit().name(),
                c.isJoker());
    }
}
