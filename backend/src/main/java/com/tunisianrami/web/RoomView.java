package com.tunisianrami.web;

import com.tunisianrami.engine.RuleSet;

import java.util.List;

/** Public room state. Never contains tokens or private hands. */
public record RoomView(
        String id,
        RoomStatus status,
        String hostId,
        List<PlayerLobbyView> players,
        RuleSet ruleSet,
        int maxPlayers) {}
