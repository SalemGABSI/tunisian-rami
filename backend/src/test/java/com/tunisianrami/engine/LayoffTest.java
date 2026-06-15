package com.tunisianrami.engine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.tunisianrami.engine.TestCards.c;
import static com.tunisianrami.engine.TestFixtures.player;
import static com.tunisianrami.engine.TestFixtures.riggedRound;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LayoffTest {

    // 10-J-Q-K-A now totals 50 (ace = 10), so this suite opens at 50.
    private final RuleSet rules = RuleSet.defaults().toBuilder().openingMinimum(50).build();

    @Test
    void cannotLayOffBeforeOpening() {
        // Set up: p0 melds with a high-value opener (drawing first), then play
        // hands to p1 such that they hold a card that would extend p0's meld
        // but p1 hasn't opened yet.
        Card ten = c(Rank.TEN, Suit.SPADES);
        Card jack = c(Rank.JACK, Suit.SPADES);
        Card queen = c(Rank.QUEEN, Suit.SPADES);
        Card king = c(Rank.KING, Suit.SPADES);
        Card ace = c(Rank.ACE, Suit.SPADES);
        Card filler = c(Rank.TWO, Suit.HEARTS);
        PlayerState p0 = player("p0", ten, jack, queen, king, ace, filler);
        Card nine = c(Rank.NINE, Suit.SPADES);
        Card other = c(Rank.FOUR, Suit.HEARTS);
        PlayerState p1 = player("p1", nine, other);
        Round r = riggedRound(rules,
                c(Rank.FIVE, Suit.HEARTS),
                List.of(c(Rank.EIGHT, Suit.HEARTS), c(Rank.SEVEN, Suit.DIAMONDS)),
                p0, p1);

        r.draw("p0", DrawSource.STOCK);
        r.meld("p0", List.of(List.of(ten.id(), jack.id(), queen.id(), king.id(), ace.id())));
        r.discard("p0", filler.id());
        r.draw("p1", DrawSource.STOCK);

        String meldId = r.melds().get(0).id();
        MoveResult mr = r.layoff("p1", meldId, List.of(nine.id()));
        assertFalse(mr.ok());
        assertTrue(mr.error().contains("open"));
    }

    @Test
    void layOffExtendsOwnSequence() {
        Card ten = c(Rank.TEN, Suit.SPADES);
        Card jack = c(Rank.JACK, Suit.SPADES);
        Card queen = c(Rank.QUEEN, Suit.SPADES);
        Card king = c(Rank.KING, Suit.SPADES);
        Card ace = c(Rank.ACE, Suit.SPADES);
        Card nine = c(Rank.NINE, Suit.SPADES); // for layoff
        Card filler = c(Rank.TWO, Suit.HEARTS);
        PlayerState p0 = player("p0", ten, jack, queen, king, ace, nine, filler);
        PlayerState p1 = player("p1", c(Rank.SEVEN, Suit.CLUBS));
        Round r = riggedRound(rules,
                c(Rank.FIVE, Suit.HEARTS),
                List.of(c(Rank.EIGHT, Suit.HEARTS)),
                p0, p1);

        r.draw("p0", DrawSource.STOCK);
        assertTrue(r.meld("p0", List.of(
                List.of(ten.id(), jack.id(), queen.id(), king.id(), ace.id()))).ok());
        String meldId = r.melds().get(0).id();
        MoveResult mr = r.layoff("p0", meldId, List.of(nine.id()));
        assertTrue(mr.ok(), mr.error());
        assertEquals(6, r.melds().get(0).combination().cards().size());
    }

    @Test
    void layOffOnOpponentsAllowedByDefault() {
        Card ten = c(Rank.TEN, Suit.SPADES);
        Card jack = c(Rank.JACK, Suit.SPADES);
        Card queen = c(Rank.QUEEN, Suit.SPADES);
        Card king = c(Rank.KING, Suit.SPADES);
        Card ace = c(Rank.ACE, Suit.SPADES);
        Card filler0 = c(Rank.TWO, Suit.HEARTS);
        PlayerState p0 = player("p0", ten, jack, queen, king, ace, filler0);
        Card nine = c(Rank.NINE, Suit.SPADES);
        Card sevenC = c(Rank.SEVEN, Suit.CLUBS);
        Card sevenD = c(Rank.SEVEN, Suit.DIAMONDS);
        Card sevenH = c(Rank.SEVEN, Suit.HEARTS);
        Card filler1 = c(Rank.THREE, Suit.DIAMONDS);
        PlayerState p1 = player("p1", nine, sevenC, sevenD, sevenH, filler1);
        Round r = riggedRound(rules,
                c(Rank.FIVE, Suit.HEARTS),
                List.of(c(Rank.EIGHT, Suit.HEARTS), c(Rank.SIX, Suit.CLUBS)),
                p0, p1);

        // p0 opens
        r.draw("p0", DrawSource.STOCK);
        r.meld("p0", List.of(List.of(ten.id(), jack.id(), queen.id(), king.id(), ace.id())));
        r.discard("p0", filler0.id());
        // p1 opens with a set of sevens (3 * 7 = 21 — not enough to open by default).
        // Loosen the opening minimum for this test by using a tailored ruleset.
        // Instead, repeat with a relaxed ruleset for p1's open.
        RuleSet relaxed = rules.toBuilder().openingMinimum(20).build();
        Round r2 = riggedRound(relaxed,
                c(Rank.FIVE, Suit.HEARTS),
                List.of(c(Rank.EIGHT, Suit.HEARTS), c(Rank.SIX, Suit.CLUBS)),
                player("p0", ten, jack, queen, king, ace, filler0),
                player("p1", nine, sevenC, sevenD, sevenH, filler1));
        r2.draw("p0", DrawSource.STOCK);
        r2.meld("p0", List.of(List.of(ten.id(), jack.id(), queen.id(), king.id(), ace.id())));
        r2.discard("p0", filler0.id());
        r2.draw("p1", DrawSource.STOCK);
        assertTrue(r2.meld("p1", List.of(List.of(sevenC.id(), sevenD.id(), sevenH.id()))).ok());
        String p0Meld = r2.melds().get(0).id();
        MoveResult mr = r2.layoff("p1", p0Meld, List.of(nine.id()));
        assertTrue(mr.ok(), mr.error());
    }

    @Test
    void layOffOnOpponentsCanBeForbiddenByRules() {
        RuleSet strict = rules.toBuilder()
                .openingMinimum(20)
                .allowLayoffOnOpponents(false)
                .build();
        Card ten = c(Rank.TEN, Suit.SPADES);
        Card jack = c(Rank.JACK, Suit.SPADES);
        Card queen = c(Rank.QUEEN, Suit.SPADES);
        Card king = c(Rank.KING, Suit.SPADES);
        Card ace = c(Rank.ACE, Suit.SPADES);
        Card filler0 = c(Rank.TWO, Suit.HEARTS);
        Card nine = c(Rank.NINE, Suit.SPADES);
        Card sevenC = c(Rank.SEVEN, Suit.CLUBS);
        Card sevenD = c(Rank.SEVEN, Suit.DIAMONDS);
        Card sevenH = c(Rank.SEVEN, Suit.HEARTS);
        Card filler1 = c(Rank.THREE, Suit.DIAMONDS);
        Round r = riggedRound(strict,
                c(Rank.FIVE, Suit.HEARTS),
                List.of(c(Rank.EIGHT, Suit.HEARTS), c(Rank.SIX, Suit.CLUBS)),
                player("p0", ten, jack, queen, king, ace, filler0),
                player("p1", nine, sevenC, sevenD, sevenH, filler1));
        r.draw("p0", DrawSource.STOCK);
        r.meld("p0", List.of(List.of(ten.id(), jack.id(), queen.id(), king.id(), ace.id())));
        r.discard("p0", filler0.id());
        r.draw("p1", DrawSource.STOCK);
        assertTrue(r.meld("p1", List.of(List.of(sevenC.id(), sevenD.id(), sevenH.id()))).ok());

        String p0Meld = r.melds().get(0).id();
        MoveResult mr = r.layoff("p1", p0Meld, List.of(nine.id()));
        assertFalse(mr.ok());
        assertTrue(mr.error().contains("opponents"));
    }
}
