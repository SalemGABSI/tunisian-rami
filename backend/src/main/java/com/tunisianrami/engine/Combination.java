package com.tunisianrami.engine;

import java.util.List;

/**
 * A validated, resolved combination ready to be played on the table.
 * Built by {@link Combinations#analyze}.
 */
public sealed interface Combination permits Combination.Sequence, Combination.RankSet {

    enum Type { SEQUENCE, SET }

    List<Card> cards();
    Type type();
    int meldValue(RuleSet rules);
    int jokerCount();

    /**
     * Same-suit run of consecutive positions. {@code positions[i]} is the
     * sequence position that {@code cards().get(i)} occupies (1=ace low,
     * 14=ace high, 2..13 face). Jokers receive the missing positions.
     */
    record Sequence(List<Card> cards, Suit suit, int[] positions) implements Combination {
        public Sequence {
            cards = List.copyOf(cards);
            positions = positions.clone();
        }

        @Override
        public int[] positions() { return positions.clone(); }

        @Override
        public Type type() { return Type.SEQUENCE; }

        @Override
        public int meldValue(RuleSet rules) {
            int total = 0;
            for (int p : positions) total += positionValue(p, rules);
            return total;
        }

        @Override
        public int jokerCount() {
            int n = 0;
            for (Card c : cards) if (c.isJoker()) n++;
            return n;
        }

        public int startPosition() { return positions[indexOfMin()]; }
        public int endPosition() { return positions[indexOfMax()]; }

        private int indexOfMin() {
            int min = positions[0], idx = 0;
            for (int i = 1; i < positions.length; i++) {
                if (positions[i] < min) { min = positions[i]; idx = i; }
            }
            return idx;
        }

        private int indexOfMax() {
            int max = positions[0], idx = 0;
            for (int i = 1; i < positions.length; i++) {
                if (positions[i] > max) { max = positions[i]; idx = i; }
            }
            return idx;
        }

        private static int positionValue(int p, RuleSet rules) {
            if (p == 1) return 1;                      // ace low (bottom of A-2-3)
            if (p == 14) return rules.aceScoreValue(); // ace high (top of Q-K-A)
            if (p >= 11 && p <= 13) return 10;          // J / Q / K
            return p;                                   // 2..10 face
        }
    }

    /** Three or four cards of the same rank (distinct suits by default). */
    record RankSet(List<Card> cards, Rank rank) implements Combination {
        public RankSet {
            cards = List.copyOf(cards);
        }

        @Override
        public Type type() { return Type.SET; }

        @Override
        public int meldValue(RuleSet rules) {
            return cards.size() * Scoring.rankPenalty(rank, rules);
        }

        @Override
        public int jokerCount() {
            int n = 0;
            for (Card c : cards) if (c.isJoker()) n++;
            return n;
        }
    }
}
