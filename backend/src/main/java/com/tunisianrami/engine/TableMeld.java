package com.tunisianrami.engine;

/**
 * A combination that has been played on the table. The {@code id} is stable so
 * subsequent lay-offs and joker-swaps can reference it; {@code combination} may
 * be replaced when the meld grows or its jokers are swapped.
 */
public record TableMeld(String id, String ownerId, Combination combination) {
    public TableMeld withCombination(Combination next) {
        return new TableMeld(id, ownerId, next);
    }
}
