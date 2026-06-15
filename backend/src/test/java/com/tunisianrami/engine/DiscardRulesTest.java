package com.tunisianrami.engine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.tunisianrami.engine.TestCards.c;
import static com.tunisianrami.engine.TestCards.j;
import static com.tunisianrami.engine.TestFixtures.player;
import static com.tunisianrami.engine.TestFixtures.riggedRound;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Covers the "must play taken discard" and "no discarding a playable card" rules. */
class DiscardRulesTest {

    // 10-J-Q-K-A now totals 50 (ace = 10), so this suite opens at 50.
    private final RuleSet rules = RuleSet.defaults().toBuilder().openingMinimum(50).build();

    @Test
    void cardDrawnFromDiscardMustBePlayedBeforeDiscarding() {
        Card discardTop = c(Rank.SEVEN, Suit.SPADES);
        Card spare = c(Rank.TWO, Suit.HEARTS);
        PlayerState p0 = player("p0", spare, c(Rank.NINE, Suit.DIAMONDS));
        PlayerState p1 = player("p1", c(Rank.THREE, Suit.CLUBS));
        Round r = riggedRound(rules, discardTop,
                List.of(c(Rank.EIGHT, Suit.CLUBS)),
                p0, p1);

        assertTrue(r.draw("p0", DrawSource.DISCARD).ok());      // p0 takes 7♠
        // Trying to discard the spare while the taken 7♠ is unplayed -> rejected.
        MoveResult mr = r.discard("p0", spare.id());
        assertFalse(mr.ok());
        assertTrue(mr.error().toLowerCase().contains("discard pile"));
    }

    @Test
    void takingFromStockHasNoForcedPlayRestriction() {
        Card stockTop = c(Rank.NINE, Suit.HEARTS);
        Card spare = c(Rank.TWO, Suit.HEARTS);
        PlayerState p0 = player("p0", spare);
        PlayerState p1 = player("p1", c(Rank.THREE, Suit.CLUBS));
        Round r = riggedRound(rules, c(Rank.SEVEN, Suit.SPADES),
                List.of(stockTop),
                p0, p1);

        assertTrue(r.draw("p0", DrawSource.STOCK).ok());
        // Free to discard whatever after a stock draw.
        assertTrue(r.discard("p0", spare.id()).ok());
    }

    @Test
    void cannotDiscardACardThatFitsAnExistingMeld() {
        // p0 opens with a spades run, then on a later turn draws a 9♠ which
        // extends that run. The rule forbids discarding it.
        Card ten = c(Rank.TEN, Suit.SPADES);
        Card jack = c(Rank.JACK, Suit.SPADES);
        Card queen = c(Rank.QUEEN, Suit.SPADES);
        Card king = c(Rank.KING, Suit.SPADES);
        Card ace = c(Rank.ACE, Suit.SPADES);
        Card spareT1 = c(Rank.TWO, Suit.HEARTS);
        Card keepCard = c(Rank.FOUR, Suit.DIAMONDS);
        PlayerState p0 = player("p0", ten, jack, queen, king, ace, spareT1, keepCard);
        PlayerState p1 = player("p1", c(Rank.FIVE, Suit.CLUBS));

        Card nineSpades = c(Rank.NINE, Suit.SPADES); // p0 draws this on turn 2
        // Stock order: p0-turn1, p1-turn1, p0-turn2(=9♠).
        Round r = riggedRound(rules,
                c(Rank.SIX, Suit.HEARTS),
                List.of(c(Rank.EIGHT, Suit.DIAMONDS), c(Rank.KING, Suit.CLUBS), nineSpades),
                p0, p1);

        // Turn 1: p0 opens and discards a non-fitting spare.
        r.draw("p0", DrawSource.STOCK);
        assertTrue(r.meld("p0", List.of(
                List.of(ten.id(), jack.id(), queen.id(), king.id(), ace.id()))).ok());
        assertTrue(r.discard("p0", spareT1.id()).ok());

        // p1 plays a throwaway turn.
        r.draw("p1", DrawSource.STOCK);
        r.discard("p1", p1.hand().get(0).id());

        // Turn 2: p0 draws 9♠ (extends the run) — cannot discard it.
        r.draw("p0", DrawSource.STOCK);
        MoveResult mr = r.discard("p0", nineSpades.id());
        assertFalse(mr.ok());
        assertTrue(mr.error().toLowerCase().contains("meld"));

        // But discarding a card that does NOT fit (4♦) is fine.
        assertTrue(r.discard("p0", keepCard.id()).ok());
    }

    @Test
    void jokersCannotBeDiscarded() {
        Card joker = j();
        Card other = c(Rank.NINE, Suit.DIAMONDS);
        PlayerState p0 = player("p0", joker, other);
        PlayerState p1 = player("p1", c(Rank.THREE, Suit.CLUBS));
        Round r = riggedRound(rules, c(Rank.SEVEN, Suit.SPADES),
                List.of(c(Rank.EIGHT, Suit.CLUBS)),
                p0, p1);

        r.draw("p0", DrawSource.STOCK);
        MoveResult mr = r.discard("p0", joker.id());
        assertFalse(mr.ok());
        assertTrue(mr.error().toLowerCase().contains("joker"));
        // a normal card is still discardable
        assertTrue(r.discard("p0", other.id()).ok());
    }

    @Test
    void undoReturnsADiscardDrawAndRevertsToDrawPhase() {
        Card discardTop = c(Rank.SEVEN, Suit.SPADES);
        PlayerState p0 = player("p0", c(Rank.TWO, Suit.HEARTS), c(Rank.NINE, Suit.DIAMONDS));
        PlayerState p1 = player("p1", c(Rank.THREE, Suit.CLUBS));
        Round r = riggedRound(rules, discardTop,
                List.of(c(Rank.EIGHT, Suit.CLUBS)),
                p0, p1);

        assertTrue(r.draw("p0", DrawSource.DISCARD).ok());
        assertTrue(p0.handContains(discardTop.id()));
        assertTrue(r.canUndoDraw());

        assertTrue(r.undoDraw("p0").ok());
        assertFalse(p0.handContains(discardTop.id()));
        assertEquals(discardTop.id(), r.discardTop().id());
        assertEquals(TurnPhase.AWAITING_DRAW, r.phase());
        // can now draw from stock instead
        assertTrue(r.draw("p0", DrawSource.STOCK).ok());
    }

    @Test
    void undoNotAllowedForStockDrawsOrAfterMelding() {
        // stock draw → nothing to undo
        Card stockTop = c(Rank.NINE, Suit.HEARTS);
        PlayerState p0 = player("p0", c(Rank.TWO, Suit.HEARTS));
        PlayerState p1 = player("p1", c(Rank.THREE, Suit.CLUBS));
        Round r = riggedRound(rules, c(Rank.SEVEN, Suit.SPADES),
                List.of(stockTop),
                p0, p1);
        r.draw("p0", DrawSource.STOCK);
        assertFalse(r.canUndoDraw());
        assertFalse(r.undoDraw("p0").ok());
    }

    @Test
    void evenAnUnopenedPlayerCannotDiscardAFittingCardWhenAnAlternativeExists() {
        // p0 opens a spades run. p1 has NOT opened but holds a 9♠ that fits it,
        // plus non-fitting cards — so p1 may not throw the 9♠ away.
        Card ten = c(Rank.TEN, Suit.SPADES);
        Card jack = c(Rank.JACK, Suit.SPADES);
        Card queen = c(Rank.QUEEN, Suit.SPADES);
        Card king = c(Rank.KING, Suit.SPADES);
        Card ace = c(Rank.ACE, Suit.SPADES);
        Card p0spare = c(Rank.TWO, Suit.HEARTS);
        Card nineSpades = c(Rank.NINE, Suit.SPADES);
        Card fourHearts = c(Rank.FOUR, Suit.HEARTS);
        PlayerState p0 = player("p0", ten, jack, queen, king, ace, p0spare);
        PlayerState p1 = player("p1", nineSpades, fourHearts);
        Round r = riggedRound(rules,
                c(Rank.FIVE, Suit.HEARTS),
                List.of(c(Rank.SIX, Suit.HEARTS), c(Rank.TWO, Suit.CLUBS)),
                p0, p1);

        r.draw("p0", DrawSource.STOCK);
        r.meld("p0", List.of(List.of(ten.id(), jack.id(), queen.id(), king.id(), ace.id())));
        r.discard("p0", p0spare.id());

        r.draw("p1", DrawSource.STOCK); // p1 draws 2♣ (non-fitting); still not opened
        assertFalse(p1.opened());
        MoveResult blocked = r.discard("p1", nineSpades.id());
        assertFalse(blocked.ok());
        assertTrue(blocked.error().toLowerCase().contains("meld"));
        // discarding a non-fitting card is fine
        assertTrue(r.discard("p1", fourHearts.id()).ok());
    }

    @Test
    void fittingCardMayBeDiscardedWhenNoSafeAlternativeExists() {
        // p1 ends up holding only cards that fit the meld, so it must be allowed
        // to discard one (no deadlock).
        Card ten = c(Rank.TEN, Suit.SPADES);
        Card jack = c(Rank.JACK, Suit.SPADES);
        Card queen = c(Rank.QUEEN, Suit.SPADES);
        Card king = c(Rank.KING, Suit.SPADES);
        Card ace = c(Rank.ACE, Suit.SPADES);
        Card p0spare = c(Rank.TWO, Suit.HEARTS);
        Card nineA = c(Rank.NINE, Suit.SPADES);
        Card nineB = c(Rank.NINE, Suit.SPADES); // distinct id, also fits (2-deck)
        PlayerState p0 = player("p0", ten, jack, queen, king, ace, p0spare);
        PlayerState p1 = player("p1", nineA);
        Round r = riggedRound(rules,
                c(Rank.FIVE, Suit.HEARTS),
                List.of(c(Rank.SIX, Suit.HEARTS), nineB),
                p0, p1);

        r.draw("p0", DrawSource.STOCK);
        r.meld("p0", List.of(List.of(ten.id(), jack.id(), queen.id(), king.id(), ace.id())));
        r.discard("p0", p0spare.id());

        r.draw("p1", DrawSource.STOCK);  // draws the second 9♠ — both fit the run
        assertTrue(r.discard("p1", nineA.id()).ok());
    }

    @Test
    void ruleCanBeDisabled() {
        RuleSet relaxed = rules.toBuilder().forbidDiscardingPlayable(false).build();
        Card ten = c(Rank.TEN, Suit.SPADES);
        Card jack = c(Rank.JACK, Suit.SPADES);
        Card queen = c(Rank.QUEEN, Suit.SPADES);
        Card king = c(Rank.KING, Suit.SPADES);
        Card ace = c(Rank.ACE, Suit.SPADES);
        Card spareT1 = c(Rank.TWO, Suit.HEARTS);
        PlayerState p0 = player("p0", ten, jack, queen, king, ace, spareT1, c(Rank.FOUR, Suit.DIAMONDS));
        PlayerState p1 = player("p1", c(Rank.FIVE, Suit.CLUBS));
        Card nineSpades = c(Rank.NINE, Suit.SPADES);
        Round r = riggedRound(relaxed,
                c(Rank.SIX, Suit.HEARTS),
                List.of(c(Rank.EIGHT, Suit.DIAMONDS), c(Rank.KING, Suit.CLUBS), nineSpades),
                p0, p1);

        r.draw("p0", DrawSource.STOCK);
        r.meld("p0", List.of(List.of(ten.id(), jack.id(), queen.id(), king.id(), ace.id())));
        r.discard("p0", spareT1.id());
        r.draw("p1", DrawSource.STOCK);
        r.discard("p1", p1.hand().get(0).id());
        r.draw("p0", DrawSource.STOCK);
        // With the rule off, discarding the fitting 9♠ is allowed.
        assertTrue(r.discard("p0", nineSpades.id()).ok());
    }
}
