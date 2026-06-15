package com.tunisianrami.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CardTest {

    @Test
    void naturalCardHasRankAndSuit() {
        Card c = Card.of("c1", Rank.SEVEN, Suit.CLUBS);
        assertEquals(Rank.SEVEN, c.rank());
        assertEquals(Suit.CLUBS, c.suit());
        assertFalse(c.isJoker());
    }

    @Test
    void jokerHasNoRankOrSuit() {
        Card j = Card.joker("j1");
        assertTrue(j.isJoker());
        assertNull(j.rank());
        assertNull(j.suit());
    }

    @Test
    void naturalRequiresBothRankAndSuit() {
        assertThrows(IllegalArgumentException.class,
                () -> Card.of("x", null, Suit.HEARTS));
        assertThrows(IllegalArgumentException.class,
                () -> Card.of("x", Rank.ACE, null));
    }

    @Test
    void cardsWithSameIdAreEqual() {
        Card a = Card.of("same", Rank.TWO, Suit.DIAMONDS);
        Card b = Card.of("same", Rank.TWO, Suit.DIAMONDS);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void cardsWithDifferentIdsAreNotEqual() {
        Card a = Card.of("a", Rank.TWO, Suit.DIAMONDS);
        Card b = Card.of("b", Rank.TWO, Suit.DIAMONDS);
        assertNotEquals(a, b);
    }
}
