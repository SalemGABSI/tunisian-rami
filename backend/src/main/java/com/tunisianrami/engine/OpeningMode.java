package com.tunisianrami.engine;

/**
 * How the opening minimum (first-meld threshold) behaves across rounds.
 *
 * <ul>
 *   <li>{@link #FIXED} — the same minimum every round.</li>
 *   <li>{@link #INCREMENTAL} — starts at the base minimum and rises by
 *       {@code openingIncrement} each subsequent round.</li>
 * </ul>
 */
public enum OpeningMode {
    FIXED,
    INCREMENTAL
}
