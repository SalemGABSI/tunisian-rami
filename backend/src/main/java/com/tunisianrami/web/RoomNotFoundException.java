package com.tunisianrami.web;

/** Surfaced as HTTP 404 by {@link RoomController}. */
public class RoomNotFoundException extends RuntimeException {
    public RoomNotFoundException(String id) {
        super("room " + id + " not found");
    }
}
