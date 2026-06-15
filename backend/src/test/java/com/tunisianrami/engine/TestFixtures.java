package com.tunisianrami.engine;

import java.util.Arrays;
import java.util.List;

/** Helpers for building rigged players and rounds in state-machine tests. */
final class TestFixtures {

    static PlayerState player(String id, Card... hand) {
        PlayerState p = new PlayerState(new PlayerSeat(id, id));
        for (Card c : hand) p.addToHand(c);
        return p;
    }

    /** A player already flagged as having opened, for scoring scenarios. */
    static PlayerState openedPlayer(String id, Card... hand) {
        PlayerState p = player(id, hand);
        p.markOpened();
        return p;
    }

    static Round riggedRound(RuleSet rules, Card discardTop, List<Card> stockTopToBottom, PlayerState... players) {
        return Round.createForTest(rules, Arrays.asList(players), discardTop, stockTopToBottom);
    }
}
