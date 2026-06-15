package com.tunisianrami.ws;

/**
 * A pre-written quick message broadcast to everyone in the room. {@code sound}
 * is an optional voice-clip filename under {@code /assets} that every client
 * plays when the message arrives.
 */
public record ChatMessage(String playerId, String nickname, String text, String sound) {}
