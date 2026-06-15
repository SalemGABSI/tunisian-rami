package com.tunisianrami.engine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.tunisianrami.engine.TestCards.c;
import static com.tunisianrami.engine.TestCards.j;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ScoringTest {

    private final RuleSet rules = RuleSet.defaults();

    @Test
    void numberCardsScoreFaceValue() {
        assertEquals(2, Scoring.cardPenalty(c(Rank.TWO, Suit.CLUBS), rules));
        assertEquals(10, Scoring.cardPenalty(c(Rank.TEN, Suit.CLUBS), rules));
    }

    @Test
    void faceCardsScoreTen() {
        assertEquals(10, Scoring.cardPenalty(c(Rank.JACK, Suit.HEARTS), rules));
        assertEquals(10, Scoring.cardPenalty(c(Rank.QUEEN, Suit.HEARTS), rules));
        assertEquals(10, Scoring.cardPenalty(c(Rank.KING, Suit.HEARTS), rules));
    }

    @Test
    void aceScoresTenByDefault() {
        assertEquals(10, Scoring.cardPenalty(c(Rank.ACE, Suit.SPADES), rules));
    }

    @Test
    void aceCanScoreOneWhenConfigured() {
        RuleSet aceLow = rules.toBuilder().aceScoreValue(1).build();
        assertEquals(1, Scoring.cardPenalty(c(Rank.ACE, Suit.SPADES), aceLow));
    }

    @Test
    void jokerScoresTwentyFiveByDefault() {
        assertEquals(25, Scoring.cardPenalty(j(), rules));
    }

    @Test
    void jokerScoreIsConfigurable() {
        RuleSet pricey = rules.toBuilder().jokerScoreValue(50).build();
        assertEquals(50, Scoring.cardPenalty(j(), pricey));
    }

    @Test
    void handPenaltyOfEmptyHandIsZero() {
        assertEquals(0, Scoring.handPenalty(List.of(), rules));
    }

    @Test
    void handPenaltySumsCardPenalties() {
        List<Card> hand = List.of(
                c(Rank.FIVE, Suit.CLUBS),
                c(Rank.KING, Suit.DIAMONDS),
                j(),
                c(Rank.ACE, Suit.HEARTS));
        // 5 + 10 + 25 + 10 = 50 (ace = 10)
        assertEquals(50, Scoring.handPenalty(hand, rules));
    }
}
