package com.tunisianrami.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tunisian Rami uses 2 standard 52-card decks + 4 jokers = 108 cards.
 * Each card carries a stable unique id so duplicates can be tracked through
 * the round (drawing, melding, joker-swap, lay-off).
 */
public final class Deck {

    private Deck() {}

    public static final int TOTAL_CARDS = 108;

    public static List<Card> freshUnshuffled() {
        List<Card> cards = new ArrayList<>(TOTAL_CARDS);
        for (int copy = 1; copy <= 2; copy++) {
            for (Suit suit : Suit.values()) {
                for (Rank rank : Rank.values()) {
                    cards.add(Card.of(cardId(rank, suit, copy), rank, suit));
                }
            }
        }
        for (int j = 1; j <= 4; j++) {
            cards.add(Card.joker("J" + j));
        }
        return cards;
    }

    public static List<Card> shuffled(long seed) {
        List<Card> cards = freshUnshuffled();
        Collections.shuffle(cards, new Random(seed));
        return cards;
    }

    private static String cardId(Rank rank, Suit suit, int copy) {
        return rank.name() + "-" + suit.name() + "-" + copy;
    }
}
