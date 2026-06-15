package com.tunisianrami.engine;

/** Outcome of a single state-machine move. */
public record MoveResult(
        boolean ok,
        String error,
        boolean roundEnded,
        boolean gameEnded) {

    public static MoveResult success() {
        return new MoveResult(true, null, false, false);
    }

    public static MoveResult roundOver() {
        return new MoveResult(true, null, true, false);
    }

    public static MoveResult gameOver() {
        return new MoveResult(true, null, true, true);
    }

    public static MoveResult fail(String reason) {
        return new MoveResult(false, reason, false, false);
    }
}
