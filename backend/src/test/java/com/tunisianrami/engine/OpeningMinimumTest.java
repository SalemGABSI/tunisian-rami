package com.tunisianrami.engine;

import org.junit.jupiter.api.Test;

import static com.tunisianrami.engine.TestCards.c;
import static com.tunisianrami.engine.TestCards.hand;
import static com.tunisianrami.engine.TestCards.j;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Meld values feed the opening minimum check (default 51 pts).
 * Joker values track the position the joker occupies in the combination.
 */
class OpeningMinimumTest {

    private final RuleSet rules = RuleSet.defaults();

    @Test
    void aceLowRunSumsAsOnePlus() {
        var seq = ((Combination.Sequence) Combinations.analyzeSequence(
                hand(c(Rank.ACE, Suit.CLUBS),
                        c(Rank.TWO, Suit.CLUBS),
                        c(Rank.THREE, Suit.CLUBS)),
                rules).combination());
        assertEquals(1 + 2 + 3, seq.meldValue(rules));
    }

    @Test
    void aceHighRunSumsWithAceAsTen() {
        var seq = ((Combination.Sequence) Combinations.analyzeSequence(
                hand(c(Rank.QUEEN, Suit.CLUBS),
                        c(Rank.KING, Suit.CLUBS),
                        c(Rank.ACE, Suit.CLUBS)),
                rules).combination());
        assertEquals(10 + 10 + 10, seq.meldValue(rules));
    }

    @Test
    void tenThroughAceRunSumsTo50() {
        // With ace = 10, 10-J-Q-K-A totals 10+10+10+10+10 = 50 (just under 51).
        var seq = ((Combination.Sequence) Combinations.analyzeSequence(
                hand(c(Rank.TEN, Suit.SPADES),
                        c(Rank.JACK, Suit.SPADES),
                        c(Rank.QUEEN, Suit.SPADES),
                        c(Rank.KING, Suit.SPADES),
                        c(Rank.ACE, Suit.SPADES)),
                rules).combination());
        assertEquals(50, seq.meldValue(rules));
    }

    @Test
    void jokerContributesItsResolvedPositionValue() {
        var seq = ((Combination.Sequence) Combinations.analyzeSequence(
                hand(c(Rank.FIVE, Suit.CLUBS),
                        j(),
                        c(Rank.SEVEN, Suit.CLUBS)),
                rules).combination());
        // joker stands at position 6
        assertEquals(5 + 6 + 7, seq.meldValue(rules));
    }

    @Test
    void setOfFourSevensValuesAt28() {
        var set = ((Combination.RankSet) Combinations.analyzeSet(
                hand(c(Rank.SEVEN, Suit.CLUBS),
                        c(Rank.SEVEN, Suit.DIAMONDS),
                        c(Rank.SEVEN, Suit.HEARTS),
                        c(Rank.SEVEN, Suit.SPADES)),
                rules).combination());
        assertEquals(28, set.meldValue(rules));
    }

    @Test
    void setOfFourAcesValuesAt40() {
        var set = ((Combination.RankSet) Combinations.analyzeSet(
                hand(c(Rank.ACE, Suit.CLUBS),
                        c(Rank.ACE, Suit.DIAMONDS),
                        c(Rank.ACE, Suit.HEARTS),
                        c(Rank.ACE, Suit.SPADES)),
                rules).combination());
        assertEquals(4 * 10, set.meldValue(rules));
    }

    @Test
    void openingMinimumOfZeroAcceptsAnyValidCombination() {
        RuleSet noMin = rules.toBuilder().openingMinimum(0).build();
        var seq = ((Combination.Sequence) Combinations.analyzeSequence(
                hand(c(Rank.TWO, Suit.CLUBS),
                        c(Rank.THREE, Suit.CLUBS),
                        c(Rank.FOUR, Suit.CLUBS)),
                noMin).combination());
        assertTrue(seq.meldValue(noMin) >= noMin.openingMinimum());
    }
}
