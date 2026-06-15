package com.tunisianrami.engine;

/**
 * All tunable game rules. Use {@link #defaults()} for the standard
 * open-variant Tunisian Rami configuration; use {@link Builder} for custom rooms.
 */
public record RuleSet(
        int minPlayers,
        int maxPlayers,
        int handSize,
        int openingMinimum,
        boolean allowLayoffOnOpponents,
        int maxJokersPerCombination,
        boolean setsRequireDistinctSuits,
        boolean allowJokerSwap,
        boolean ramiSecBonus,
        int aceScoreValue,
        int jokerScoreValue,
        int gameTargetTotal,
        boolean mustPlayTakenDiscard,
        boolean forbidDiscardingPlayable,
        int roundsToPlay,
        int unopenedPenalty,
        boolean forbidDiscardingJoker,
        OpeningMode openingMode,
        int openingIncrement
) {

    public RuleSet {
        if (minPlayers < 2 || maxPlayers > 4 || minPlayers > maxPlayers) {
            throw new IllegalArgumentException("players must be in 2..4 with min <= max");
        }
        if (handSize < 1) throw new IllegalArgumentException("handSize must be positive");
        if (openingMinimum < 0) throw new IllegalArgumentException("openingMinimum cannot be negative");
        if (maxJokersPerCombination < 0) throw new IllegalArgumentException("maxJokersPerCombination cannot be negative");
        if (aceScoreValue != 1 && aceScoreValue != 10 && aceScoreValue != 11) {
            throw new IllegalArgumentException("aceScoreValue must be 1, 10, or 11");
        }
        if (jokerScoreValue < 0) throw new IllegalArgumentException("jokerScoreValue cannot be negative");
        if (gameTargetTotal < 1) throw new IllegalArgumentException("gameTargetTotal must be positive");
        if (roundsToPlay < 1) throw new IllegalArgumentException("roundsToPlay must be positive");
        if (unopenedPenalty < 0) throw new IllegalArgumentException("unopenedPenalty cannot be negative");
        if (openingMode == null) throw new IllegalArgumentException("openingMode is required");
        if (openingIncrement < 0) throw new IllegalArgumentException("openingIncrement cannot be negative");
    }

    /**
     * The first-meld threshold for a given (1-based) round. {@link OpeningMode#FIXED}
     * ignores the round; {@link OpeningMode#INCREMENTAL} adds
     * {@code openingIncrement} per round past the first.
     */
    public int openingMinimumForRound(int roundNumber) {
        if (openingMode == OpeningMode.FIXED) return openingMinimum;
        return openingMinimum + Math.max(0, roundNumber - 1) * openingIncrement;
    }

    public static RuleSet defaults() {
        return new RuleSet(
                2, 4,
                14,
                51,
                true,
                2,
                true,
                true,
                true,
                10,
                25,
                500,
                true,
                true,
                3,
                100,
                true,
                OpeningMode.FIXED,
                10
        );
    }

    public Builder toBuilder() {
        return new Builder()
                .minPlayers(minPlayers).maxPlayers(maxPlayers)
                .handSize(handSize)
                .openingMinimum(openingMinimum)
                .allowLayoffOnOpponents(allowLayoffOnOpponents)
                .maxJokersPerCombination(maxJokersPerCombination)
                .setsRequireDistinctSuits(setsRequireDistinctSuits)
                .allowJokerSwap(allowJokerSwap)
                .ramiSecBonus(ramiSecBonus)
                .aceScoreValue(aceScoreValue)
                .jokerScoreValue(jokerScoreValue)
                .gameTargetTotal(gameTargetTotal)
                .mustPlayTakenDiscard(mustPlayTakenDiscard)
                .forbidDiscardingPlayable(forbidDiscardingPlayable)
                .roundsToPlay(roundsToPlay)
                .unopenedPenalty(unopenedPenalty)
                .forbidDiscardingJoker(forbidDiscardingJoker)
                .openingMode(openingMode)
                .openingIncrement(openingIncrement);
    }

    public static final class Builder {
        private int minPlayers = 2;
        private int maxPlayers = 4;
        private int handSize = 14;
        private int openingMinimum = 51;
        private boolean allowLayoffOnOpponents = true;
        private int maxJokersPerCombination = 1;
        private boolean setsRequireDistinctSuits = true;
        private boolean allowJokerSwap = true;
        private boolean ramiSecBonus = true;
        private int aceScoreValue = 10;
        private int jokerScoreValue = 25;
        private int gameTargetTotal = 500;
        private boolean mustPlayTakenDiscard = true;
        private boolean forbidDiscardingPlayable = true;
        private int roundsToPlay = 3;
        private int unopenedPenalty = 100;
        private boolean forbidDiscardingJoker = true;
        private OpeningMode openingMode = OpeningMode.FIXED;
        private int openingIncrement = 10;

        public Builder minPlayers(int v) { this.minPlayers = v; return this; }
        public Builder maxPlayers(int v) { this.maxPlayers = v; return this; }
        public Builder handSize(int v) { this.handSize = v; return this; }
        public Builder openingMinimum(int v) { this.openingMinimum = v; return this; }
        public Builder allowLayoffOnOpponents(boolean v) { this.allowLayoffOnOpponents = v; return this; }
        public Builder maxJokersPerCombination(int v) { this.maxJokersPerCombination = v; return this; }
        public Builder setsRequireDistinctSuits(boolean v) { this.setsRequireDistinctSuits = v; return this; }
        public Builder allowJokerSwap(boolean v) { this.allowJokerSwap = v; return this; }
        public Builder ramiSecBonus(boolean v) { this.ramiSecBonus = v; return this; }
        public Builder aceScoreValue(int v) { this.aceScoreValue = v; return this; }
        public Builder jokerScoreValue(int v) { this.jokerScoreValue = v; return this; }
        public Builder gameTargetTotal(int v) { this.gameTargetTotal = v; return this; }
        public Builder mustPlayTakenDiscard(boolean v) { this.mustPlayTakenDiscard = v; return this; }
        public Builder forbidDiscardingPlayable(boolean v) { this.forbidDiscardingPlayable = v; return this; }
        public Builder roundsToPlay(int v) { this.roundsToPlay = v; return this; }
        public Builder unopenedPenalty(int v) { this.unopenedPenalty = v; return this; }
        public Builder forbidDiscardingJoker(boolean v) { this.forbidDiscardingJoker = v; return this; }
        public Builder openingMode(OpeningMode v) { this.openingMode = v; return this; }
        public Builder openingIncrement(int v) { this.openingIncrement = v; return this; }

        public RuleSet build() {
            return new RuleSet(
                    minPlayers, maxPlayers, handSize, openingMinimum,
                    allowLayoffOnOpponents, maxJokersPerCombination,
                    setsRequireDistinctSuits, allowJokerSwap, ramiSecBonus,
                    aceScoreValue, jokerScoreValue, gameTargetTotal,
                    mustPlayTakenDiscard, forbidDiscardingPlayable,
                    roundsToPlay, unopenedPenalty, forbidDiscardingJoker,
                    openingMode, openingIncrement
            );
        }
    }
}
