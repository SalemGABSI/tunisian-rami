package com.tunisianrami.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Tiny helper for building Cards in tests without manual id juggling. */
final class TestCards {

    private static final AtomicInteger ID = new AtomicInteger();

    static Card c(Rank rank, Suit suit) {
        return Card.of("t-" + rank + "-" + suit + "-" + ID.incrementAndGet(), rank, suit);
    }

    static Card j() {
        return Card.joker("t-joker-" + ID.incrementAndGet());
    }

    static List<Card> hand(Card... cs) {
        List<Card> out = new ArrayList<>(cs.length);
        for (Card c : cs) out.add(c);
        return out;
    }
}
