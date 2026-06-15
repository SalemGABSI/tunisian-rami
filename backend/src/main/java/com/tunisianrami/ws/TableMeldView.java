package com.tunisianrami.ws;

import com.tunisianrami.engine.Combination;
import com.tunisianrami.engine.RuleSet;
import com.tunisianrami.engine.TableMeld;

import java.util.ArrayList;
import java.util.List;

/**
 * Wire view of a meld on the table. The arrays {@code positions}, {@code suit},
 * and {@code rank} are populated only for the relevant meld type so clients can
 * render jokers in their resolved role.
 */
public record TableMeldView(
        String id,
        String ownerId,
        String type,
        List<CardDto> cards,
        int[] positions,
        String suit,
        String rank,
        int meldValue) {

    public static TableMeldView from(TableMeld meld, RuleSet rules) {
        Combination c = meld.combination();
        List<CardDto> cards = new ArrayList<>(c.cards().size());
        for (var card : c.cards()) cards.add(CardDto.from(card));
        if (c instanceof Combination.Sequence seq) {
            return new TableMeldView(
                    meld.id(),
                    meld.ownerId(),
                    "SEQUENCE",
                    cards,
                    seq.positions(),
                    seq.suit().name(),
                    null,
                    seq.meldValue(rules));
        }
        Combination.RankSet set = (Combination.RankSet) c;
        return new TableMeldView(
                meld.id(),
                meld.ownerId(),
                "SET",
                cards,
                null,
                null,
                set.rank().name(),
                set.meldValue(rules));
    }
}
