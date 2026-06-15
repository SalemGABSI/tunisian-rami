package com.tunisianrami.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleSetTest {

    @Test
    void defaultsMatchSpec() {
        RuleSet d = RuleSet.defaults();
        assertEquals(2, d.minPlayers());
        assertEquals(4, d.maxPlayers());
        assertEquals(14, d.handSize());
        assertEquals(51, d.openingMinimum());
        assertEquals(2, d.maxJokersPerCombination());
        assertEquals(10, d.aceScoreValue());
        assertEquals(25, d.jokerScoreValue());
        assertEquals(500, d.gameTargetTotal());
        assertTrue(d.allowLayoffOnOpponents());
        assertTrue(d.setsRequireDistinctSuits());
        assertTrue(d.allowJokerSwap());
        assertTrue(d.ramiSecBonus());
    }

    @Test
    void builderProducesCustomConfiguration() {
        RuleSet custom = RuleSet.defaults().toBuilder()
                .openingMinimum(0)
                .maxJokersPerCombination(2)
                .aceScoreValue(1)
                .jokerScoreValue(30)
                .build();
        assertEquals(0, custom.openingMinimum());
        assertEquals(2, custom.maxJokersPerCombination());
        assertEquals(1, custom.aceScoreValue());
        assertEquals(30, custom.jokerScoreValue());
    }

    @Test
    void rejectsImpossiblePlayerCounts() {
        assertThrows(IllegalArgumentException.class,
                () -> RuleSet.defaults().toBuilder().minPlayers(1).build());
        assertThrows(IllegalArgumentException.class,
                () -> RuleSet.defaults().toBuilder().maxPlayers(5).build());
    }

    @Test
    void fixedOpeningModeIgnoresRound() {
        RuleSet easy = RuleSet.defaults(); // FIXED 51
        assertEquals(51, easy.openingMinimumForRound(1));
        assertEquals(51, easy.openingMinimumForRound(5));
    }

    @Test
    void incrementalOpeningModeRisesEachRound() {
        RuleSet medium = RuleSet.defaults().toBuilder()
                .openingMinimum(51).openingMode(OpeningMode.INCREMENTAL).openingIncrement(10)
                .build();
        assertEquals(51, medium.openingMinimumForRound(1));
        assertEquals(61, medium.openingMinimumForRound(2));
        assertEquals(71, medium.openingMinimumForRound(3));

        RuleSet hard = medium.toBuilder().openingMinimum(71).build();
        assertEquals(71, hard.openingMinimumForRound(1));
        assertEquals(81, hard.openingMinimumForRound(2));
    }

    @Test
    void aceScoreValueMustBeOneOrEleven() {
        assertThrows(IllegalArgumentException.class,
                () -> RuleSet.defaults().toBuilder().aceScoreValue(5).build());
    }
}
