package com.tunisianrami.engine;

import org.junit.jupiter.api.Test;

import static com.tunisianrami.engine.TestCards.c;
import static com.tunisianrami.engine.TestCards.hand;
import static com.tunisianrami.engine.TestCards.j;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SetTest {

    private final RuleSet rules = RuleSet.defaults();

    @Test
    void validThreeCardSetOfDistinctSuits() {
        Combinations.Result r = Combinations.analyzeSet(
                hand(c(Rank.SEVEN, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.DIAMONDS),
                        c(Rank.SEVEN, Suit.HEARTS)),
                rules);
        assertTrue(r.valid(), r.error());
        Combination.RankSet set = (Combination.RankSet) r.combination();
        assertEquals(Rank.SEVEN, set.rank());
    }

    @Test
    void validFourCardSetOfDistinctSuits() {
        Combinations.Result r = Combinations.analyzeSet(
                hand(c(Rank.SEVEN, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.DIAMONDS),
                        c(Rank.SEVEN, Suit.HEARTS),
                        c(Rank.SEVEN, Suit.SPADES)),
                rules);
        assertTrue(r.valid(), r.error());
    }

    @Test
    void rejectsSetOfFiveCards() {
        Combinations.Result r = Combinations.analyzeSet(
                hand(c(Rank.SEVEN, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.DIAMONDS),
                        c(Rank.SEVEN, Suit.HEARTS),
                        c(Rank.SEVEN, Suit.SPADES),
                        c(Rank.SEVEN, Suit.CLUBS)),
                rules);
        assertFalse(r.valid());
    }

    @Test
    void rejectsTwoCardSet() {
        Combinations.Result r = Combinations.analyzeSet(
                hand(c(Rank.SEVEN, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.DIAMONDS)),
                rules);
        assertFalse(r.valid());
    }

    @Test
    void rejectsMixedRanks() {
        Combinations.Result r = Combinations.analyzeSet(
                hand(c(Rank.SEVEN, Suit.CLUBS),
                        c(Rank.EIGHT, Suit.DIAMONDS),
                        c(Rank.SEVEN, Suit.HEARTS)),
                rules);
        assertFalse(r.valid());
    }

    @Test
    void rejectsDuplicateSuitsByDefault() {
        Combinations.Result r = Combinations.analyzeSet(
                hand(c(Rank.SEVEN, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.DIAMONDS)),
                rules);
        assertFalse(r.valid());
    }

    @Test
    void allowsDuplicateSuitsWhenConfigured() {
        RuleSet relaxed = rules.toBuilder().setsRequireDistinctSuits(false).build();
        Combinations.Result r = Combinations.analyzeSet(
                hand(c(Rank.SEVEN, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.DIAMONDS)),
                relaxed);
        assertTrue(r.valid(), r.error());
    }

    @Test
    void jokerStandsInForMissingSuit() {
        Combinations.Result r = Combinations.analyzeSet(
                hand(c(Rank.SEVEN, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.DIAMONDS),
                        j()),
                rules);
        assertTrue(r.valid(), r.error());
        Combination.RankSet set = (Combination.RankSet) r.combination();
        assertEquals(Rank.SEVEN, set.rank());
        assertEquals(1, set.jokerCount());
    }

    @Test
    void rejectsThreeCardSetWithTwoJokers() {
        // 1 natural + 2 jokers — naturals < jokers, illegal.
        Combinations.Result r = Combinations.analyzeSet(
                hand(c(Rank.SEVEN, Suit.CLUBS),
                        j(),
                        j()),
                rules);
        assertFalse(r.valid());
    }

    @Test
    void allowsFourCardSetWithTwoJokers() {
        // 2 distinct-suit naturals + 2 jokers — naturals >= jokers, within max 2.
        Combinations.Result r = Combinations.analyzeSet(
                hand(c(Rank.SEVEN, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.DIAMONDS),
                        j(),
                        j()),
                rules);
        assertTrue(r.valid(), r.error());
        Combination.RankSet set = (Combination.RankSet) r.combination();
        assertEquals(2, set.jokerCount());
        assertEquals(Rank.SEVEN, set.rank());
    }
}
