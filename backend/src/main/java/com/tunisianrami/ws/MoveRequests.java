package com.tunisianrami.ws;

import com.tunisianrami.engine.DrawSource;

import java.util.List;

/** Incoming gameplay request payloads. */
public final class MoveRequests {

    private MoveRequests() {}

    public record DrawRequest(DrawSource source) {}

    public record MeldRequest(List<List<String>> combinations) {}

    public record LayoffRequest(String meldId, List<String> cardIds) {}

    public record JokerSwapRequest(String meldId, int jokerIndex, String cardId) {}

    public record DiscardRequest(String cardId) {}

    public record MessageRequest(String text, String sound) {}
}
