package com.tunisianrami.engine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.tunisianrami.engine.TestCards.c;
import static com.tunisianrami.engine.TestFixtures.player;
import static com.tunisianrami.engine.TestFixtures.riggedRound;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeldTest {

    // 10-J-Q-K-A now totals 50 (ace = 10), so this suite opens at 50.
    private final RuleSet rules = RuleSet.defaults().toBuilder().openingMinimum(50).build();

    @Test
    void openingMeldBelowMinimumIsRejected() {
        Card a = c(Rank.ACE, Suit.CLUBS);
        Card two = c(Rank.TWO, Suit.CLUBS);
        Card three = c(Rank.THREE, Suit.CLUBS);
        Card filler = c(Rank.NINE, Suit.HEARTS);
        PlayerState p0 = player("p0", a, two, three, filler);
        PlayerState p1 = player("p1", c(Rank.SEVEN, Suit.SPADES));
        Round r = riggedRound(rules,
                c(Rank.FIVE, Suit.SPADES),
                List.of(c(Rank.EIGHT, Suit.SPADES)),
                p0, p1);

        r.draw("p0", DrawSource.STOCK);
        MoveResult mr = r.meld("p0", List.of(List.of(a.id(), two.id(), three.id())));
        assertFalse(mr.ok());
        assertTrue(mr.error().contains("first meld"));
        assertFalse(p0.opened());
    }

    @Test
    void openingMeldAtOrAboveMinimumOpensPlayer() {
        Card ten = c(Rank.TEN, Suit.SPADES);
        Card jack = c(Rank.JACK, Suit.SPADES);
        Card queen = c(Rank.QUEEN, Suit.SPADES);
        Card king = c(Rank.KING, Suit.SPADES);
        Card ace = c(Rank.ACE, Suit.SPADES);
        Card filler = c(Rank.TWO, Suit.HEARTS);
        PlayerState p0 = player("p0", ten, jack, queen, king, ace, filler);
        PlayerState p1 = player("p1", c(Rank.SEVEN, Suit.CLUBS));
        Round r = riggedRound(rules,
                c(Rank.FIVE, Suit.CLUBS),
                List.of(c(Rank.EIGHT, Suit.HEARTS)),
                p0, p1);

        r.draw("p0", DrawSource.STOCK);
        MoveResult mr = r.meld("p0", List.of(
                List.of(ten.id(), jack.id(), queen.id(), king.id(), ace.id())));
        assertTrue(mr.ok(), mr.error());
        assertTrue(p0.opened());
        assertEquals(1, r.melds().size());
    }

    @Test
    void invalidCombinationAtomicallyRejected() {
        // Mix of unrelated cards. None of them leave the hand if the call fails.
        Card a = c(Rank.TWO, Suit.CLUBS);
        Card b = c(Rank.NINE, Suit.HEARTS);
        Card c1 = c(Rank.KING, Suit.SPADES);
        Card filler = c(Rank.FIVE, Suit.DIAMONDS);
        PlayerState p0 = player("p0", a, b, c1, filler);
        PlayerState p1 = player("p1", c(Rank.SEVEN, Suit.CLUBS));
        Round r = riggedRound(rules,
                c(Rank.FIVE, Suit.CLUBS),
                List.of(c(Rank.EIGHT, Suit.HEARTS)),
                p0, p1);

        r.draw("p0", DrawSource.STOCK);
        MoveResult mr = r.meld("p0", List.of(List.of(a.id(), b.id(), c1.id())));
        assertFalse(mr.ok());
        assertEquals(5, p0.handSize()); // 4 + 1 from draw, none removed
        assertEquals(0, r.melds().size());
    }

    @Test
    void rejectsReuseOfSameCardAcrossCombinations() {
        Card sevenC = c(Rank.SEVEN, Suit.CLUBS);
        Card sevenD = c(Rank.SEVEN, Suit.DIAMONDS);
        Card sevenH = c(Rank.SEVEN, Suit.HEARTS);
        Card sevenS = c(Rank.SEVEN, Suit.SPADES);
        Card extra = c(Rank.TWO, Suit.CLUBS);
        PlayerState p0 = player("p0", sevenC, sevenD, sevenH, sevenS, extra);
        PlayerState p1 = player("p1", c(Rank.NINE, Suit.HEARTS));
        Round r = riggedRound(rules,
                c(Rank.FIVE, Suit.HEARTS),
                List.of(c(Rank.EIGHT, Suit.SPADES)),
                p0, p1);

        r.draw("p0", DrawSource.STOCK);
        MoveResult mr = r.meld("p0", List.of(
                List.of(sevenC.id(), sevenD.id(), sevenH.id()),
                List.of(sevenC.id(), sevenS.id()))); // sevenC reused
        assertFalse(mr.ok());
        assertTrue(mr.error().contains("twice"));
    }

    @Test
    void rejectsMeldThatWouldEmptyHandWithoutDiscard() {
        // Only enough cards to form one meld and nothing else to discard.
        Card ten = c(Rank.TEN, Suit.SPADES);
        Card jack = c(Rank.JACK, Suit.SPADES);
        Card queen = c(Rank.QUEEN, Suit.SPADES);
        Card king = c(Rank.KING, Suit.SPADES);
        Card ace = c(Rank.ACE, Suit.SPADES);
        PlayerState p0 = player("p0", ten, jack, queen, king); // 4 cards
        PlayerState p1 = player("p1", c(Rank.NINE, Suit.HEARTS));
        Round r = riggedRound(rules,
                c(Rank.FIVE, Suit.HEARTS),
                List.of(ace), // p0 draws this for a 5-card hand
                p0, p1);

        r.draw("p0", DrawSource.STOCK); // p0 hand = 5 (10,J,Q,K,A spades)
        MoveResult mr = r.meld("p0", List.of(
                List.of(ten.id(), jack.id(), queen.id(), king.id(), ace.id())));
        assertFalse(mr.ok());
        assertTrue(mr.error().contains("at least one card"));
    }
}
