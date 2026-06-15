package com.tunisianrami.engine;

import java.util.Objects;

public final class Card {

    private final String id;
    private final Rank rank;
    private final Suit suit;
    private final boolean joker;

    private Card(String id, Rank rank, Suit suit, boolean joker) {
        this.id = Objects.requireNonNull(id, "id");
        this.rank = rank;
        this.suit = suit;
        this.joker = joker;
        if (joker) {
            if (rank != null || suit != null) {
                throw new IllegalArgumentException("joker must not carry a rank or suit");
            }
        } else {
            if (rank == null || suit == null) {
                throw new IllegalArgumentException("natural card requires rank and suit");
            }
        }
    }

    public static Card of(String id, Rank rank, Suit suit) {
        return new Card(id, rank, suit, false);
    }

    public static Card joker(String id) {
        return new Card(id, null, null, true);
    }

    public String id() { return id; }
    public Rank rank() { return rank; }
    public Suit suit() { return suit; }
    public boolean isJoker() { return joker; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Card other && id.equals(other.id);
    }

    @Override
    public int hashCode() { return id.hashCode(); }

    @Override
    public String toString() {
        return joker ? "🃏(" + id + ")" : rank + "-" + suit + "(" + id + ")";
    }
}
