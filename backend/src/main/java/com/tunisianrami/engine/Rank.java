package com.tunisianrami.engine;

public enum Rank {
    ACE(1),
    TWO(2),
    THREE(3),
    FOUR(4),
    FIVE(5),
    SIX(6),
    SEVEN(7),
    EIGHT(8),
    NINE(9),
    TEN(10),
    JACK(11),
    QUEEN(12),
    KING(13);

    public static final int ACE_LOW_POSITION = 1;
    public static final int ACE_HIGH_POSITION = 14;

    private final int sequencePosition;

    Rank(int sequencePosition) {
        this.sequencePosition = sequencePosition;
    }

    public int sequencePosition() {
        return sequencePosition;
    }
}
