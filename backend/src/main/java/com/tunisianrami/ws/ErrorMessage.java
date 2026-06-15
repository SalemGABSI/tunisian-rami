package com.tunisianrami.ws;

/** Rejection payload sent on {@code /user/queue/error}. */
public record ErrorMessage(String error) {}
