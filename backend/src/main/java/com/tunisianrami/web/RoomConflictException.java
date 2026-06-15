package com.tunisianrami.web;

/** Lobby rule violation surfaced as HTTP 409. */
public class RoomConflictException extends RuntimeException {
    public RoomConflictException(String message) {
        super(message);
    }
}
