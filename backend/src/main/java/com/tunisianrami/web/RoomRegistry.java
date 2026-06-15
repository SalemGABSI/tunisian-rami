package com.tunisianrami.web;

import com.tunisianrami.engine.RuleSet;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * In-memory room store. Keyed by {@code roomId}; entries live until JVM exit
 * (no persistence in MVP).
 */
@Component
public class RoomRegistry {

    private static final String ID_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"; // no 0/O/1/I
    private final SecureRandom random = new SecureRandom();
    private final ConcurrentMap<String, Room> rooms = new ConcurrentHashMap<>();

    public Room create(RuleSet ruleSet, String hostNickname) {
        for (int attempt = 0; attempt < 8; attempt++) {
            String id = generateRoomId();
            Room candidate = Room.create(id, ruleSet, hostNickname, UUID.randomUUID().getMostSignificantBits());
            if (rooms.putIfAbsent(id, candidate) == null) {
                return candidate;
            }
        }
        throw new IllegalStateException("could not allocate a unique room id; please retry");
    }

    public Room get(String id) {
        Room r = rooms.get(id);
        if (r == null) throw new RoomNotFoundException(id);
        return r;
    }

    public Room remove(String id) {
        return rooms.remove(id);
    }

    public Collection<Room> all() {
        return rooms.values();
    }

    private String generateRoomId() {
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) sb.append(ID_ALPHABET.charAt(random.nextInt(ID_ALPHABET.length())));
        return sb.toString();
    }
}
