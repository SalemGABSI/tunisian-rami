package com.tunisianrami.web;

import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Tracks which player ids in a room are bots (no STOMP session). Looked up by
 * the move pipeline so it can auto-drive their turns.
 */
@Component
public class BotRegistry {

    private final ConcurrentMap<String, Set<String>> botsByRoom = new ConcurrentHashMap<>();

    public void register(String roomId, String botPlayerId) {
        botsByRoom.computeIfAbsent(roomId, k -> ConcurrentHashMap.newKeySet()).add(botPlayerId);
    }

    public boolean isBot(String roomId, String playerId) {
        Set<String> bots = botsByRoom.get(roomId);
        return bots != null && bots.contains(playerId);
    }

    public int botCount(String roomId) {
        Set<String> bots = botsByRoom.get(roomId);
        return bots == null ? 0 : bots.size();
    }
}
