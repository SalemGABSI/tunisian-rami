package com.tunisianrami.engine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.tunisianrami.engine.TestCards.c;
import static com.tunisianrami.engine.TestFixtures.player;
import static com.tunisianrami.engine.TestFixtures.riggedRound;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TurnFlowTest {

    private final RuleSet rules = RuleSet.defaults();

    @Test
    void mustDrawBeforeAnythingElse() {
        PlayerState p0 = player("p0", c(Rank.TWO, Suit.CLUBS));
        PlayerState p1 = player("p1", c(Rank.THREE, Suit.CLUBS));
        Round r = riggedRound(rules,
                c(Rank.SEVEN, Suit.SPADES),
                List.of(c(Rank.EIGHT, Suit.SPADES)),
                p0, p1);

        MoveResult mr = r.discard("p0", p0.hand().get(0).id());
        assertFalse(mr.ok());
        assertTrue(mr.error().contains("wrong phase"));
    }

    @Test
    void nonActivePlayerCannotMove() {
        PlayerState p0 = player("p0", c(Rank.TWO, Suit.CLUBS));
        PlayerState p1 = player("p1", c(Rank.THREE, Suit.CLUBS));
        Round r = riggedRound(rules,
                c(Rank.SEVEN, Suit.SPADES),
                List.of(c(Rank.EIGHT, Suit.SPADES)),
                p0, p1);

        MoveResult mr = r.draw("p1", DrawSource.STOCK);
        assertFalse(mr.ok());
        assertTrue(mr.error().contains("not your turn"));
    }

    @Test
    void drawFromStockMovesTopCardToHand() {
        Card topOfStock = c(Rank.NINE, Suit.HEARTS);
        PlayerState p0 = player("p0", c(Rank.TWO, Suit.CLUBS));
        PlayerState p1 = player("p1", c(Rank.THREE, Suit.CLUBS));
        Round r = riggedRound(rules,
                c(Rank.SEVEN, Suit.SPADES),
                List.of(topOfStock, c(Rank.TEN, Suit.HEARTS)),
                p0, p1);

        assertTrue(r.draw("p0", DrawSource.STOCK).ok());
        assertEquals(TurnPhase.AWAITING_DISCARD, r.phase());
        assertEquals(2, p0.handSize());
        assertTrue(p0.handContains(topOfStock.id()));
        assertEquals(1, r.stockCount());
    }

    @Test
    void drawFromDiscardMovesTopOfDiscardToHand() {
        Card discardTop = c(Rank.SEVEN, Suit.SPADES);
        PlayerState p0 = player("p0", c(Rank.TWO, Suit.CLUBS));
        PlayerState p1 = player("p1", c(Rank.THREE, Suit.CLUBS));
        Round r = riggedRound(rules,
                discardTop,
                List.of(c(Rank.EIGHT, Suit.SPADES)),
                p0, p1);

        assertTrue(r.draw("p0", DrawSource.DISCARD).ok());
        assertEquals(2, p0.handSize());
        assertTrue(p0.handContains(discardTop.id()));
        assertEquals(0, r.discardCount());
    }

    @Test
    void discardEndsTurnAndAdvancesToNextPlayer() {
        Card stockTop = c(Rank.NINE, Suit.HEARTS);
        PlayerState p0 = player("p0", c(Rank.TWO, Suit.CLUBS));
        PlayerState p1 = player("p1", c(Rank.THREE, Suit.CLUBS));
        Round r = riggedRound(rules,
                c(Rank.SEVEN, Suit.SPADES),
                List.of(stockTop),
                p0, p1);

        r.draw("p0", DrawSource.STOCK);
        Card toDiscard = p0.hand().get(0);
        assertTrue(r.discard("p0", toDiscard.id()).ok());
        assertEquals(1, r.currentPlayerIndex());
        assertEquals("p1", r.currentPlayer().id());
        assertEquals(TurnPhase.AWAITING_DRAW, r.phase());
        assertEquals(toDiscard.id(), r.discardTop().id());
    }

    @Test
    void emptyStockTriggersReshuffleFromDiscardPile() {
        // Disable the "must play taken discard" restriction so this test can
        // freely draw from the discard pile while exercising reshuffle mechanics.
        RuleSet free = rules.toBuilder().mustPlayTakenDiscard(false).build();
        // Build a small game state where stock has one card and discard has several.
        PlayerState p0 = player("p0", c(Rank.TWO, Suit.CLUBS));
        PlayerState p1 = player("p1", c(Rank.THREE, Suit.CLUBS));
        Round r = riggedRound(free,
                c(Rank.SEVEN, Suit.SPADES),
                List.of(c(Rank.NINE, Suit.HEARTS)),
                p0, p1);

        // Pad the discard pile by simulating a few draw/discard cycles.
        r.draw("p0", DrawSource.STOCK);                          // stock now 0, p0 hand 2
        r.discard("p0", p0.hand().get(0).id());                  // discard grows
        r.draw("p1", DrawSource.DISCARD);                        // p1 takes the discard top
        r.discard("p1", p1.hand().get(0).id());                  // discard grows
        // Stock is empty now. Force a STOCK draw to trigger the reshuffle.
        MoveResult mr = r.draw("p0", DrawSource.STOCK);
        assertTrue(mr.ok(), mr.error());
        // After reshuffle the discard pile retains just one card (the previous top).
        assertEquals(1, r.discardCount());
    }
}
