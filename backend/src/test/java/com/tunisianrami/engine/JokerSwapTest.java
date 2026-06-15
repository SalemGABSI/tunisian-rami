package com.tunisianrami.engine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.tunisianrami.engine.TestCards.c;
import static com.tunisianrami.engine.TestCards.j;
import static com.tunisianrami.engine.TestFixtures.player;
import static com.tunisianrami.engine.TestFixtures.riggedRound;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JokerSwapTest {

    private final RuleSet rules = RuleSet.defaults().toBuilder()
            .openingMinimum(0) // simplifies setup
            .forbidDiscardingPlayable(false) // these tests focus on joker-swap, not discard rules
            .build();

    @Test
    void jokerSwapPullsJokerIntoHandAndRequiresItToBePlayed() {
        Card fiveC = c(Rank.FIVE, Suit.CLUBS);
        Card joker = j();
        Card sevenC = c(Rank.SEVEN, Suit.CLUBS);
        Card sixC = c(Rank.SIX, Suit.CLUBS);                 // swap-in natural
        Card spareToDiscard = c(Rank.NINE, Suit.HEARTS);
        Card sixH = c(Rank.SIX, Suit.HEARTS);                // for second meld using the joker
        Card sevenH = c(Rank.SEVEN, Suit.HEARTS);
        PlayerState p0 = player("p0", fiveC, joker, sevenC, sixC, sixH, sevenH, spareToDiscard);
        PlayerState p1 = player("p1", c(Rank.TWO, Suit.HEARTS));
        Round r = riggedRound(rules,
                c(Rank.FIVE, Suit.HEARTS),
                List.of(c(Rank.EIGHT, Suit.DIAMONDS)),
                p0, p1);

        r.draw("p0", DrawSource.STOCK);
        // Lay down 5C-J-7C as a clubs sequence (joker stands for 6C).
        assertTrue(r.meld("p0", List.of(List.of(fiveC.id(), joker.id(), sevenC.id()))).ok());
        String meldId = r.melds().get(0).id();

        // Locate the joker's index inside the meld.
        int jokerIdx = -1;
        var cards = r.melds().get(0).combination().cards();
        for (int i = 0; i < cards.size(); i++) if (cards.get(i).isJoker()) { jokerIdx = i; break; }
        assertTrue(jokerIdx >= 0);

        // Swap: give 6C in exchange for the joker.
        assertTrue(r.jokerSwap("p0", meldId, jokerIdx, sixC.id()).ok());
        assertTrue(p0.handContains(joker.id()));
        assertFalse(p0.handContains(sixC.id()));

        // Try to discard while the freed joker is still in hand — rejected.
        MoveResult bad = r.discard("p0", spareToDiscard.id());
        assertFalse(bad.ok());
        assertTrue(bad.error().contains("joker"));

        // Play the joker into a new meld with 6H + 7H, then discard.
        assertTrue(r.meld("p0", List.of(List.of(sixH.id(), joker.id(), sevenH.id())))
                .ok(), "expected joker to fit hearts run");
        assertTrue(r.discard("p0", spareToDiscard.id()).ok());
    }

    @Test
    void rejectsSwapInThatDoesNotFitTheJokerSlot() {
        Card fiveC = c(Rank.FIVE, Suit.CLUBS);
        Card joker = j();
        Card sevenC = c(Rank.SEVEN, Suit.CLUBS);
        Card wrong = c(Rank.QUEEN, Suit.SPADES);
        Card filler = c(Rank.TWO, Suit.HEARTS);
        PlayerState p0 = player("p0", fiveC, joker, sevenC, wrong, filler);
        PlayerState p1 = player("p1", c(Rank.NINE, Suit.HEARTS));
        Round r = riggedRound(rules,
                c(Rank.FIVE, Suit.HEARTS),
                List.of(c(Rank.EIGHT, Suit.DIAMONDS)),
                p0, p1);

        r.draw("p0", DrawSource.STOCK);
        assertTrue(r.meld("p0", List.of(List.of(fiveC.id(), joker.id(), sevenC.id()))).ok());
        String meldId = r.melds().get(0).id();

        int jokerIdx = -1;
        var cards = r.melds().get(0).combination().cards();
        for (int i = 0; i < cards.size(); i++) if (cards.get(i).isJoker()) { jokerIdx = i; break; }

        MoveResult mr = r.jokerSwap("p0", meldId, jokerIdx, wrong.id());
        assertFalse(mr.ok());
        assertTrue(p0.handContains(wrong.id())); // unchanged
        assertFalse(p0.handContains(joker.id())); // unchanged
    }

    @Test
    void swapDisabledByRules() {
        RuleSet noSwap = rules.toBuilder().allowJokerSwap(false).build();
        Card fiveC = c(Rank.FIVE, Suit.CLUBS);
        Card joker = j();
        Card sevenC = c(Rank.SEVEN, Suit.CLUBS);
        Card sixC = c(Rank.SIX, Suit.CLUBS);
        Card filler = c(Rank.NINE, Suit.HEARTS);
        PlayerState p0 = player("p0", fiveC, joker, sevenC, sixC, filler);
        PlayerState p1 = player("p1", c(Rank.TWO, Suit.HEARTS));
        Round r = riggedRound(noSwap,
                c(Rank.FIVE, Suit.HEARTS),
                List.of(c(Rank.EIGHT, Suit.DIAMONDS)),
                p0, p1);

        r.draw("p0", DrawSource.STOCK);
        assertTrue(r.meld("p0", List.of(List.of(fiveC.id(), joker.id(), sevenC.id()))).ok());
        String meldId = r.melds().get(0).id();

        MoveResult mr = r.jokerSwap("p0", meldId, 1, sixC.id());
        assertFalse(mr.ok());
        assertTrue(mr.error().contains("disabled"));
    }
}
