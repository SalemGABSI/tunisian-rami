package com.tunisianrami.web;

import com.tunisianrami.engine.Game;
import com.tunisianrami.engine.PlayerSeat;
import com.tunisianrami.engine.PlayerState;
import com.tunisianrami.engine.RuleSet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A lobby or in-progress room. Thread-safe via {@code synchronized} mutating
 * methods; reads on {@link RoomRegistry} use a {@code ConcurrentHashMap}.
 */
public final class Room {

    public record SeatedPlayer(String playerId, String token) {}

    private final String id;
    private final RuleSet ruleSet;
    private final long shuffleSeed;
    private final String hostId;
    private final List<PlayerSeat> seats = new ArrayList<>();
    private final Map<String, String> tokenToPlayerId = new HashMap<>();
    private final Map<String, String> playerIdToToken = new HashMap<>();
    private RoomStatus status = RoomStatus.LOBBY;
    private Game game;

    private Room(String id, RuleSet ruleSet, String hostId, long shuffleSeed) {
        this.id = id;
        this.ruleSet = ruleSet;
        this.hostId = hostId;
        this.shuffleSeed = shuffleSeed;
    }

    /** Creates a room and seats the host. */
    public static Room create(String roomId, RuleSet ruleSet, String hostNickname, long shuffleSeed) {
        validateNickname(hostNickname);
        String hostId = generatePlayerId();
        Room room = new Room(roomId, ruleSet, hostId, shuffleSeed);
        room.seatInternal(hostId, hostNickname);
        return room;
    }

    public String id() { return id; }
    public RuleSet ruleSet() { return ruleSet; }
    public String hostId() { return hostId; }
    public synchronized RoomStatus status() { return status; }
    public synchronized List<PlayerSeat> seats() { return Collections.unmodifiableList(new ArrayList<>(seats)); }
    public synchronized Game game() { return game; }

    /** Maps a player token back to a player id, or {@code null} for unknown tokens. */
    public synchronized String playerIdForToken(String token) {
        return tokenToPlayerId.get(token);
    }

    /** Nickname for a seated player id (falls back to the id if unknown). */
    public synchronized String nicknameOf(String playerId) {
        for (PlayerSeat s : seats) {
            if (s.id().equals(playerId)) return s.nickname();
        }
        return playerId;
    }

    /** Looks up the host's token (used for testing). */
    public synchronized String tokenForPlayer(String playerId) {
        return playerIdToToken.get(playerId);
    }

    /** Seats the host (returned by {@link #create}); same data as {@link #join}. */
    public synchronized SeatedPlayer hostSeated() {
        return new SeatedPlayer(hostId, playerIdToToken.get(hostId));
    }

    public synchronized SeatedPlayer join(String nickname) {
        validateNickname(nickname);
        if (status != RoomStatus.LOBBY) {
            throw new RoomConflictException("room is not accepting players");
        }
        if (seats.size() >= ruleSet.maxPlayers()) {
            throw new RoomConflictException("room is full");
        }
        for (PlayerSeat s : seats) {
            if (s.nickname().equalsIgnoreCase(nickname)) {
                throw new RoomConflictException("nickname already taken");
            }
        }
        return seatInternal(generatePlayerId(), nickname);
    }

    /** Seats a bot (no human-facing token consumer). Returned token is unused. */
    public synchronized SeatedPlayer joinAsBot() {
        if (status != RoomStatus.LOBBY) {
            throw new RoomConflictException("room is not accepting players");
        }
        if (seats.size() >= ruleSet.maxPlayers()) {
            throw new RoomConflictException("room is full");
        }
        String nickname;
        for (int i = 1; ; i++) {
            String candidate = "Bot-" + i;
            boolean taken = false;
            for (PlayerSeat s : seats) {
                if (s.nickname().equalsIgnoreCase(candidate)) { taken = true; break; }
            }
            if (!taken) { nickname = candidate; break; }
        }
        return seatInternal(generatePlayerId(), nickname);
    }

    /**
     * Drives {@link Game#completeRound()} forward. Returns {@code true} when
     * the game has ended (status flipped to {@link RoomStatus#ENDED}).
     */
    public synchronized boolean completeRound() {
        if (game == null) return false;
        Game.CompletionOutcome outcome = game.completeRound();
        if (outcome == Game.CompletionOutcome.GAME_ENDED) {
            status = RoomStatus.ENDED;
            return true;
        }
        return false;
    }

    public synchronized Game start(String requesterToken) {
        if (status != RoomStatus.LOBBY) {
            throw new RoomConflictException("room is not in lobby");
        }
        String requesterId = tokenToPlayerId.get(requesterToken);
        if (requesterId == null || !requesterId.equals(hostId)) {
            throw new RoomConflictException("only the host can start the game");
        }
        if (seats.size() < ruleSet.minPlayers()) {
            throw new RoomConflictException("need at least " + ruleSet.minPlayers() + " players");
        }
        this.game = Game.start(id, new ArrayList<>(seats), ruleSet, shuffleSeed);
        this.status = RoomStatus.IN_GAME;
        return game;
    }

    private SeatedPlayer seatInternal(String playerId, String nickname) {
        PlayerSeat seat = new PlayerSeat(playerId, nickname);
        seats.add(seat);
        String token = UUID.randomUUID().toString();
        tokenToPlayerId.put(token, playerId);
        playerIdToToken.put(playerId, token);
        return new SeatedPlayer(playerId, token);
    }

    public synchronized RoomView view() {
        List<PlayerLobbyView> ps = new ArrayList<>(seats.size());
        for (PlayerSeat s : seats) {
            PlayerState pState = (game == null) ? null : findGamePlayer(s.id());
            ps.add(new PlayerLobbyView(
                    s.id(),
                    s.nickname(),
                    pState == null ? 0 : pState.handSize(),
                    pState != null && pState.opened(),
                    pState == null ? 0 : pState.score()));
        }
        return new RoomView(id, status, hostId, ps, ruleSet, ruleSet.maxPlayers());
    }

    private PlayerState findGamePlayer(String id) {
        if (game == null) return null;
        for (PlayerState p : game.players()) if (p.id().equals(id)) return p;
        return null;
    }

    private static void validateNickname(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            throw new RoomConflictException("nickname is required");
        }
        if (nickname.length() > 24) {
            throw new RoomConflictException("nickname is too long (24 char max)");
        }
    }

    private static String generatePlayerId() {
        return "p-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
