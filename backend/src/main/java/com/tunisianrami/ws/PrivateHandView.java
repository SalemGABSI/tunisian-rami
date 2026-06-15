package com.tunisianrami.ws;

import com.tunisianrami.engine.Card;
import com.tunisianrami.engine.PlayerState;

import java.util.ArrayList;
import java.util.List;

/** A player's own hand. Delivered only via {@code /user/queue/hand}. */
public record PrivateHandView(String roomId, String playerId, List<CardDto> hand) {

    public static PrivateHandView from(String roomId, PlayerState ps) {
        List<CardDto> cards = new ArrayList<>(ps.hand().size());
        for (Card c : ps.hand()) cards.add(CardDto.from(c));
        return new PrivateHandView(roomId, ps.id(), cards);
    }
}
