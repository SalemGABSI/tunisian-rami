package com.tunisianrami.engine;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * Pure functional analyzers for melds. Each {@code analyze*} call returns a
 * {@link Result} with either a resolved {@link Combination} or an error message
 * suitable for surfacing to the offending client.
 *
 * <p>The {@link #analyze(List, RuleSet)} entry point tries sequence first, then
 * set, and reports the more informative failure reason.
 */
public final class Combinations {

    private Combinations() {}

    public record Result(Combination combination, String error) {
        public static Result ok(Combination c) {
            return new Result(Objects.requireNonNull(c), null);
        }
        public static Result fail(String reason) {
            return new Result(null, Objects.requireNonNull(reason));
        }
        public boolean valid() { return combination != null; }
    }

    public static Result analyze(List<Card> cards, RuleSet rules) {
        Result asSeq = analyzeSequence(cards, rules);
        if (asSeq.valid()) return asSeq;
        Result asSet = analyzeSet(cards, rules);
        if (asSet.valid()) return asSet;
        return Result.fail("not a valid combination (sequence: " + asSeq.error() +
                "; set: " + asSet.error() + ")");
    }

    // --- Sequence -----------------------------------------------------------

    public static Result analyzeSequence(List<Card> cards, RuleSet rules) {
        if (cards == null || cards.size() < 3) {
            return Result.fail("a sequence needs at least 3 cards");
        }
        if (cards.size() > Rank.ACE_HIGH_POSITION) {
            return Result.fail("sequence longer than the legal range");
        }

        List<Card> naturals = new ArrayList<>();
        int jokerCount = 0;
        for (Card c : cards) {
            if (c.isJoker()) jokerCount++;
            else naturals.add(c);
        }

        if (jokerCount > rules.maxJokersPerCombination()) {
            return Result.fail("at most " + rules.maxJokersPerCombination() +
                    " joker(s) per combination");
        }
        if (naturals.size() < jokerCount) {
            return Result.fail("a combination must have at least as many natural cards as jokers");
        }

        Suit suit = naturals.get(0).suit();
        for (Card n : naturals) {
            if (n.suit() != suit) {
                return Result.fail("all sequence cards must share a suit");
            }
        }

        // Aces may sit at position 1 (low) or 14 (high). Try every combination.
        int aceCount = 0;
        for (Card n : naturals) if (n.rank() == Rank.ACE) aceCount++;
        int interpretations = 1 << aceCount;

        for (int mask = 0; mask < interpretations; mask++) {
            int[] naturalPositions = naturalPositionsForOrder(naturals, mask);
            Result attempt = tryFit(cards, naturals, naturalPositions, suit);
            if (attempt.valid()) return attempt;
        }
        return Result.fail("cards are not consecutive in a single suit");
    }

    /**
     * Computes the resolved position of each natural card under the given
     * ace interpretation mask. Bit i of {@code mask} flips the i-th ace
     * (in encounter order) between low (1) and high (14).
     */
    private static int[] naturalPositionsForOrder(List<Card> naturals, int mask) {
        int[] out = new int[naturals.size()];
        int aceSeen = 0;
        for (int i = 0; i < naturals.size(); i++) {
            Card n = naturals.get(i);
            if (n.rank() == Rank.ACE) {
                boolean high = ((mask >> aceSeen) & 1) == 1;
                out[i] = high ? Rank.ACE_HIGH_POSITION : Rank.ACE_LOW_POSITION;
                aceSeen++;
            } else {
                out[i] = n.rank().sequencePosition();
            }
        }
        return out;
    }

    /**
     * Try every possible start position. The run spans {@code [start, start+N-1]}.
     * All naturals must land inside that window at distinct positions; jokers
     * fill the remaining positions.
     */
    private static Result tryFit(List<Card> originalCards,
                                 List<Card> naturals,
                                 int[] naturalPositions,
                                 Suit suit) {
        int N = originalCards.size();
        int maxStart = Rank.ACE_HIGH_POSITION - N + 1; // last valid start
        for (int start = 1; start <= maxStart; start++) {
            int end = start + N - 1;
            HashSet<Integer> used = new HashSet<>();
            boolean fits = true;
            for (int p : naturalPositions) {
                if (p < start || p > end || !used.add(p)) {
                    fits = false;
                    break;
                }
            }
            if (!fits) continue;

            List<Integer> gaps = new ArrayList<>();
            for (int p = start; p <= end; p++) {
                if (!used.contains(p)) gaps.add(p);
            }
            int jokers = N - naturals.size();
            if (gaps.size() != jokers) continue;

            // Jokers may not sit in adjacent positions of a run (two jokers
            // cannot fill consecutive ranks). gaps is ascending, so a difference
            // of 1 between neighbours means two jokers would be side by side.
            boolean adjacentJokers = false;
            for (int k = 1; k < gaps.size(); k++) {
                if (gaps.get(k) - gaps.get(k - 1) == 1) {
                    adjacentJokers = true;
                    break;
                }
            }
            if (adjacentJokers) continue;

            int[] resolved = new int[N];
            int naturalCursor = 0;
            int jokerCursor = 0;
            for (int i = 0; i < N; i++) {
                if (originalCards.get(i).isJoker()) {
                    resolved[i] = gaps.get(jokerCursor++);
                } else {
                    resolved[i] = naturalPositions[naturalCursor++];
                }
            }
            return Result.ok(new Combination.Sequence(originalCards, suit, resolved));
        }
        return Result.fail("cards are not consecutive in a single suit");
    }

    // --- Set ----------------------------------------------------------------

    public static Result analyzeSet(List<Card> cards, RuleSet rules) {
        if (cards == null || cards.size() < 3) {
            return Result.fail("a set needs at least 3 cards");
        }
        if (cards.size() > 4) {
            return Result.fail("a set has at most 4 cards");
        }

        List<Card> naturals = new ArrayList<>();
        int jokerCount = 0;
        for (Card c : cards) {
            if (c.isJoker()) jokerCount++;
            else naturals.add(c);
        }
        if (jokerCount > rules.maxJokersPerCombination()) {
            return Result.fail("at most " + rules.maxJokersPerCombination() +
                    " joker(s) per combination");
        }
        if (naturals.size() < jokerCount) {
            return Result.fail("a combination must have at least as many natural cards as jokers");
        }
        Rank rank = naturals.get(0).rank();
        for (Card n : naturals) {
            if (n.rank() != rank) {
                return Result.fail("set cards must share a rank");
            }
        }
        if (rules.setsRequireDistinctSuits()) {
            HashSet<Suit> suits = new HashSet<>();
            for (Card n : naturals) {
                if (!suits.add(n.suit())) {
                    return Result.fail("set naturals must all be different suits");
                }
            }
        }
        return Result.ok(new Combination.RankSet(cards, rank));
    }
}
