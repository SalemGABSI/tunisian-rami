package com.tunisianrami.engine;

import org.junit.jupiter.api.Test;

import static com.tunisianrami.engine.TestCards.c;
import static com.tunisianrami.engine.TestCards.hand;
import static com.tunisianrami.engine.TestCards.j;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SequenceTest {

    private final RuleSet rules = RuleSet.defaults();

    @Test
    void validSameSuitConsecutiveRun() {
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.FIVE, Suit.CLUBS),
                        c(Rank.SIX, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.CLUBS)),
                rules);
        assertTrue(r.valid(), r.error());
        Combination.Sequence seq = (Combination.Sequence) r.combination();
        assertEquals(Suit.CLUBS, seq.suit());
        assertEquals(5, seq.startPosition());
        assertEquals(7, seq.endPosition());
    }

    @Test
    void validAceLowSequence() {
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.ACE, Suit.CLUBS),
                        c(Rank.TWO, Suit.CLUBS),
                        c(Rank.THREE, Suit.CLUBS)),
                rules);
        assertTrue(r.valid(), r.error());
        Combination.Sequence seq = (Combination.Sequence) r.combination();
        assertEquals(1, seq.startPosition());
        assertEquals(3, seq.endPosition());
    }

    @Test
    void validAceHighSequence() {
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.QUEEN, Suit.HEARTS),
                        c(Rank.KING, Suit.HEARTS),
                        c(Rank.ACE, Suit.HEARTS)),
                rules);
        assertTrue(r.valid(), r.error());
        Combination.Sequence seq = (Combination.Sequence) r.combination();
        assertEquals(12, seq.startPosition());
        assertEquals(14, seq.endPosition());
    }

    @Test
    void rejectsWrapAroundKingAceTwo() {
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.KING, Suit.SPADES),
                        c(Rank.ACE, Suit.SPADES),
                        c(Rank.TWO, Suit.SPADES)),
                rules);
        assertFalse(r.valid());
        assertNotNull(r.error());
    }

    @Test
    void rejectsMixedSuits() {
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.FIVE, Suit.CLUBS),
                        c(Rank.SIX, Suit.DIAMONDS),
                        c(Rank.SEVEN, Suit.CLUBS)),
                rules);
        assertFalse(r.valid());
    }

    @Test
    void rejectsTwoCardSequence() {
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.FIVE, Suit.CLUBS),
                        c(Rank.SIX, Suit.CLUBS)),
                rules);
        assertFalse(r.valid());
    }

    @Test
    void rejectsNonContiguousNaturals() {
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.FIVE, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.CLUBS),
                        c(Rank.EIGHT, Suit.CLUBS)),
                rules);
        assertFalse(r.valid());
    }

    @Test
    void rejectsDuplicateRankInSequence() {
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.FIVE, Suit.CLUBS),
                        c(Rank.FIVE, Suit.CLUBS),
                        c(Rank.SIX, Suit.CLUBS)),
                rules);
        assertFalse(r.valid());
    }

    @Test
    void jokerFillsGapBetweenNaturals() {
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.FIVE, Suit.CLUBS),
                        j(),
                        c(Rank.SEVEN, Suit.CLUBS)),
                rules);
        assertTrue(r.valid(), r.error());
        Combination.Sequence seq = (Combination.Sequence) r.combination();
        assertEquals(5, seq.startPosition());
        assertEquals(7, seq.endPosition());
        assertEquals(1, seq.jokerCount());
        assertEquals(6, seq.positions()[1]); // joker takes position 6
    }

    @Test
    void jokerCanExtendSequenceAtEdges() {
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.FIVE, Suit.HEARTS),
                        c(Rank.SIX, Suit.HEARTS),
                        j()),
                rules);
        assertTrue(r.valid(), r.error());
        Combination.Sequence seq = (Combination.Sequence) r.combination();
        assertEquals(3, seq.cards().size());
        int joker = seq.positions()[2];
        // joker must be adjacent to the natural span; analyzer picks low side
        assertTrue(joker == 7 || joker == 4, "joker landed at " + joker);
    }

    @Test
    void rejectsSequenceExceedingMaxJokers() {
        // Default max is 2 jokers; three jokers is too many regardless of layout.
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.FIVE, Suit.HEARTS),
                        c(Rank.SEVEN, Suit.HEARTS),
                        c(Rank.NINE, Suit.HEARTS),
                        j(),
                        j(),
                        j()),
                rules);
        assertFalse(r.valid());
    }

    @Test
    void rejectsTwoJokersForcedAdjacent() {
        // A(low),2 pin the run to the bottom edge: the only legal window is
        // 1-2-3-4, so both jokers must fill 3 and 4 — adjacent, hence illegal.
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.ACE, Suit.CLUBS),
                        c(Rank.TWO, Suit.CLUBS),
                        j(),
                        j()),
                rules);
        assertFalse(r.valid());
    }

    @Test
    void allowsTwoJokersWhenSpreadable() {
        // 5,6 + two jokers can resolve to J-5-6-J (positions 4,5,6,7), which
        // keeps the jokers apart, so it is a valid meld.
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.FIVE, Suit.HEARTS),
                        c(Rank.SIX, Suit.HEARTS),
                        j(),
                        j()),
                rules);
        assertTrue(r.valid(), r.error());
    }

    @Test
    void allowsTwoNonAdjacentJokersByDefault() {
        // 5,7,9 hearts with jokers filling 6 and 8 — non-adjacent, naturals >= jokers.
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.FIVE, Suit.HEARTS),
                        c(Rank.SEVEN, Suit.HEARTS),
                        c(Rank.NINE, Suit.HEARTS),
                        j(),
                        j()),
                rules);
        assertTrue(r.valid(), r.error());
        Combination.Sequence seq = (Combination.Sequence) r.combination();
        assertEquals(2, seq.jokerCount());
        assertEquals(5, seq.startPosition());
        assertEquals(9, seq.endPosition());
    }

    @Test
    void rejectsWhenJokersOutnumberNaturals() {
        RuleSet relaxed = rules.toBuilder().maxJokersPerCombination(3).build();
        // 1 natural, 3 jokers — naturals < jokers, illegal.
        Combinations.Result r = Combinations.analyzeSequence(
                hand(c(Rank.FIVE, Suit.HEARTS),
                        j(),
                        j(),
                        j()),
                relaxed);
        assertFalse(r.valid());
    }
}
