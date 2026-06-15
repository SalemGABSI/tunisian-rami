package com.tunisianrami.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Multi-round orchestration: holds persistent player state (scores, rounds won),
 * starts new rounds, and detects game-over when any player's accumulated penalty
 * crosses {@link RuleSet#gameTargetTotal()}.
 *
 * <p>Per-round logic lives in {@link Round}; this class only sequences rounds.
 */
public final class Game {

    public enum CompletionOutcome { NEXT_ROUND_STARTED, GAME_ENDED }

    private final String id;
    private final RuleSet rules;
    private final List<PlayerState> players;
    private final Random seedGen;

    private Round currentRound;
    private int roundNumber;
    private boolean gameOver;

    private Game(String id, RuleSet rules, List<PlayerState> players, long baseSeed) {
        this.id = id;
        this.rules = rules;
        this.players = players;
        this.seedGen = new Random(baseSeed);
    }

    public static Game start(String id, List<PlayerSeat> seats, RuleSet rules, long baseSeed) {
        Objects.requireNonNull(seats, "seats");
        if (seats.size() < rules.minPlayers() || seats.size() > rules.maxPlayers()) {
            throw new IllegalArgumentException("seat count outside rules range");
        }
        List<PlayerState> ps = new ArrayList<>(seats.size());
        for (PlayerSeat s : seats) ps.add(new PlayerState(s));
        Game g = new Game(id, rules, ps, baseSeed);
        g.startNextRound();
        return g;
    }

    public String id() { return id; }
    public RuleSet rules() { return rules; }
    public List<PlayerState> players() { return Collections.unmodifiableList(players); }
    public Round currentRound() { return currentRound; }
    public int roundNumber() { return roundNumber; }
    public boolean gameOver() { return gameOver; }

    /**
     * Call once {@link Round#isOver()} is {@code true} for {@link #currentRound()}.
     * Either starts the next round or flags the game complete.
     */
    public CompletionOutcome completeRound() {
        if (currentRound == null || !currentRound.isOver()) {
            throw new IllegalStateException("current round is not over");
        }
        // The game runs for a fixed number of rounds (or until a player crosses
        // the safety target score, whichever comes first).
        if (roundNumber >= rules.roundsToPlay()) {
            gameOver = true;
            return CompletionOutcome.GAME_ENDED;
        }
        for (PlayerState p : players) {
            if (p.score() >= rules.gameTargetTotal()) {
                gameOver = true;
                return CompletionOutcome.GAME_ENDED;
            }
        }
        startNextRound();
        return CompletionOutcome.NEXT_ROUND_STARTED;
    }

    /**
     * Player with the lowest accumulated penalty wins overall. Returns {@code null}
     * while the game is still in progress.
     */
    public String overallWinnerId() {
        if (!gameOver) return null;
        PlayerState best = players.get(0);
        for (PlayerState p : players) {
            if (p.score() < best.score()) best = p;
        }
        return best.id();
    }

    private void startNextRound() {
        roundNumber++;
        currentRound = Round.start(rules, players, seedGen.nextLong(), roundNumber);
    }
}
