package com.tunisianrami.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Per-player state. {@code score} and {@code roundsWon} accumulate across rounds;
 * {@code hand} and {@code opened} reset at the start of each new round.
 */
public final class PlayerState {

    private final PlayerSeat seat;
    private final List<Card> hand = new ArrayList<>();
    private boolean opened;
    private int score;
    private int roundsWon;

    public PlayerState(PlayerSeat seat) {
        this.seat = seat;
    }

    public PlayerSeat seat() { return seat; }
    public String id() { return seat.id(); }
    public String nickname() { return seat.nickname(); }
    public List<Card> hand() { return Collections.unmodifiableList(hand); }
    public boolean opened() { return opened; }
    public int score() { return score; }
    public int roundsWon() { return roundsWon; }
    public int handSize() { return hand.size(); }

    public boolean handContains(String cardId) {
        for (Card c : hand) if (c.id().equals(cardId)) return true;
        return false;
    }

    void resetForNewRound() {
        hand.clear();
        opened = false;
    }

    void addToHand(Card card) { hand.add(card); }
    void addAllToHand(List<Card> cards) { hand.addAll(cards); }

    /** Removes the card with the given id; returns it. Throws if not present. */
    Card removeFromHand(String cardId) {
        for (int i = 0; i < hand.size(); i++) {
            if (hand.get(i).id().equals(cardId)) return hand.remove(i);
        }
        throw new IllegalStateException("card " + cardId + " not in hand");
    }

    void markOpened() { this.opened = true; }
    void addPenalty(int v) { this.score += v; }
    void incrementRoundsWon() { this.roundsWon++; }
}
