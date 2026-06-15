package com.tunisianrami.engine;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoundDealTest {

    private final RuleSet rules = RuleSet.defaults();

    private List<PlayerState> fourPlayers() {
        List<PlayerState> ps = new ArrayList<>();
        for (int i = 0; i < 4; i++) ps.add(new PlayerState(new PlayerSeat("p" + i, "P" + i)));
        return ps;
    }

    @Test
    void startDealsFourteenCardsPerPlayer() {
        List<PlayerState> ps = fourPlayers();
        Round r = Round.start(rules, ps, 7L);
        for (PlayerState p : ps) assertEquals(14, p.handSize());
    }

    @Test
    void startFlipsOneDiscardCardAndKeepsRestInStock() {
        List<PlayerState> ps = fourPlayers();
        Round r = Round.start(rules, ps, 7L);
        assertEquals(1, r.discardCount());
        assertNotNull(r.discardTop());
        assertEquals(108 - 14 * 4 - 1, r.stockCount());
    }

    @Test
    void everyDealtCardIsUnique() {
        List<PlayerState> ps = fourPlayers();
        Round r = Round.start(rules, ps, 7L);
        Set<String> seen = new HashSet<>();
        for (PlayerState p : ps) for (Card c : p.hand()) seen.add(c.id());
        seen.add(r.discardTop().id());
        // stock cards are private, but together with hands + discard should match 108 - stockCount
        assertEquals(14 * 4 + 1, seen.size());
    }

    @Test
    void firstTurnAwaitsDrawForFirstPlayer() {
        List<PlayerState> ps = fourPlayers();
        Round r = Round.start(rules, ps, 7L);
        assertEquals(0, r.currentPlayerIndex());
        assertEquals(TurnPhase.AWAITING_DRAW, r.phase());
        assertEquals("p0", r.currentPlayer().id());
    }

    @Test
    void rejectsRoundWithFewerThanTwoPlayers() {
        List<PlayerState> single = List.of(new PlayerState(new PlayerSeat("a", "a")));
        assertTrue(rules.minPlayers() == 2);
        try {
            Round.start(rules, single, 7L);
        } catch (IllegalArgumentException ex) {
            return;
        }
        throw new AssertionError("expected IllegalArgumentException");
    }
}
