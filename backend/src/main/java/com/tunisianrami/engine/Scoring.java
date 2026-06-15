package com.tunisianrami.engine;

import java.util.Collection;

/**
 * End-of-round penalty scoring. Winner gets 0; each loser sums their hand.
 * <ul>
 *   <li>Number cards (2..10) score face value.</li>
 *   <li>J / Q / K score 10.</li>
 *   <li>Ace scores {@link RuleSet#aceScoreValue()} (default 11).</li>
 *   <li>Joker scores {@link RuleSet#jokerScoreValue()} (default 25).</li>
 * </ul>
 */
public final class Scoring {

    private Scoring() {}

    public static int cardPenalty(Card card, RuleSet rules) {
        if (card.isJoker()) return rules.jokerScoreValue();
        return rankPenalty(card.rank(), rules);
    }

    public static int rankPenalty(Rank rank, RuleSet rules) {
        return switch (rank) {
            case ACE -> rules.aceScoreValue();
            case TWO -> 2;
            case THREE -> 3;
            case FOUR -> 4;
            case FIVE -> 5;
            case SIX -> 6;
            case SEVEN -> 7;
            case EIGHT -> 8;
            case NINE -> 9;
            case TEN -> 10;
            case JACK, QUEEN, KING -> 10;
        };
    }

    public static int handPenalty(Collection<Card> hand, RuleSet rules) {
        int total = 0;
        for (Card c : hand) total += cardPenalty(c, rules);
        return total;
    }
}
