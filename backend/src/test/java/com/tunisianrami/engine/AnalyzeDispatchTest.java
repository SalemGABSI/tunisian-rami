package com.tunisianrami.engine;

import org.junit.jupiter.api.Test;

import static com.tunisianrami.engine.TestCards.c;
import static com.tunisianrami.engine.TestCards.hand;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Exercises the top-level {@link Combinations#analyze} dispatcher. */
class AnalyzeDispatchTest {

    private final RuleSet rules = RuleSet.defaults();

    @Test
    void analyzePicksSequenceForRun() {
        Combinations.Result r = Combinations.analyze(
                hand(c(Rank.FIVE, Suit.CLUBS),
                        c(Rank.SIX, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.CLUBS)),
                rules);
        assertTrue(r.valid(), r.error());
        assertEquals(Combination.Type.SEQUENCE, r.combination().type());
    }

    @Test
    void analyzePicksSetForSameRank() {
        Combinations.Result r = Combinations.analyze(
                hand(c(Rank.SEVEN, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.DIAMONDS),
                        c(Rank.SEVEN, Suit.HEARTS)),
                rules);
        assertTrue(r.valid(), r.error());
        assertEquals(Combination.Type.SET, r.combination().type());
    }

    @Test
    void analyzeFailsForGarbage() {
        Combinations.Result r = Combinations.analyze(
                hand(c(Rank.TWO, Suit.CLUBS),
                        c(Rank.NINE, Suit.HEARTS),
                        c(Rank.KING, Suit.SPADES)),
                rules);
        assertFalse(r.valid());
    }
}
