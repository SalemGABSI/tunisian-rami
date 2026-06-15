package com.tunisianrami.engine;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class DeckTest {

    @Test
    void freshDeckHasOneHundredEightCards() {
        assertEquals(108, Deck.freshUnshuffled().size());
    }

    @Test
    void freshDeckIsTwoStandardDecksPlusFourJokers() {
        List<Card> cards = Deck.freshUnshuffled();
        long jokers = cards.stream().filter(Card::isJoker).count();
        long naturals = cards.size() - jokers;
        assertEquals(4, jokers);
        assertEquals(104, naturals);
        for (Suit s : Suit.values()) {
            for (Rank r : Rank.values()) {
                long count = cards.stream()
                        .filter(c -> !c.isJoker() && c.rank() == r && c.suit() == s)
                        .count();
                assertEquals(2, count, () -> "two copies expected of " + r + " of " + s);
            }
        }
    }

    @Test
    void everyCardHasAUniqueId() {
        List<Card> cards = Deck.freshUnshuffled();
        Set<String> ids = new HashSet<>();
        for (Card c : cards) ids.add(c.id());
        assertEquals(108, ids.size());
    }

    @Test
    void shuffleIsDeterministicForGivenSeed() {
        List<Card> a = Deck.shuffled(42L);
        List<Card> b = Deck.shuffled(42L);
        assertEquals(a.stream().map(Card::id).toList(),
                b.stream().map(Card::id).toList());
    }

    @Test
    void differentSeedsProduceDifferentOrderings() {
        List<Card> a = Deck.shuffled(1L);
        List<Card> b = Deck.shuffled(2L);
        assertNotEquals(a.stream().map(Card::id).toList(),
                b.stream().map(Card::id).toList());
        assertEquals(108, a.size());
    }
}
