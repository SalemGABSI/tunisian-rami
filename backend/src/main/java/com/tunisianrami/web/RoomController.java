package com.tunisianrami.web;

import com.tunisianrami.engine.OpeningMode;
import com.tunisianrami.engine.RuleSet;
import com.tunisianrami.ws.GameBroadcaster;
import com.tunisianrami.ws.GameFlow;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Lobby REST surface. Game-play moves happen over WebSocket/STOMP (milestone 4).
 *
 * <ul>
 *   <li>{@code POST /api/rooms} — create room (host nickname, optional RuleSet)</li>
 *   <li>{@code POST /api/rooms/{id}/join} — join</li>
 *   <li>{@code GET  /api/rooms/{id}} — public lobby/game info</li>
 *   <li>{@code POST /api/rooms/{id}/start} — host starts the game</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomRegistry registry;
    private final BotRegistry botRegistry;
    private final GameFlow gameFlow;
    private final GameBroadcaster broadcaster;

    public RoomController(RoomRegistry registry, BotRegistry botRegistry,
                          GameFlow gameFlow, GameBroadcaster broadcaster) {
        this.registry = registry;
        this.botRegistry = botRegistry;
        this.gameFlow = gameFlow;
        this.broadcaster = broadcaster;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreateRoomResponse create(@RequestBody CreateRoomRequest req) {
        RuleSet rules = req.ruleSet() != null ? req.ruleSet() : RuleSet.defaults();
        if (req.roundsToPlay() != null) {
            rules = rules.toBuilder().roundsToPlay(req.roundsToPlay()).build();
        }
        rules = applyDifficulty(rules, req.difficulty());
        Room room = registry.create(rules, req.nickname());
        Room.SeatedPlayer host = room.hostSeated();
        return new CreateRoomResponse(room.id(), host.playerId(), host.token());
    }

    @PostMapping("/{id}/join")
    @ResponseStatus(HttpStatus.CREATED)
    public JoinRoomResponse join(@PathVariable String id, @RequestBody JoinRoomRequest req) {
        Room room = registry.get(id);
        Room.SeatedPlayer joined = room.join(req.nickname());
        // Push the updated roster to everyone already subscribed in the lobby.
        broadcaster.broadcastState(room);
        return new JoinRoomResponse(room.id(), joined.playerId(), joined.token());
    }

    @GetMapping("/{id}")
    public RoomView view(@PathVariable String id) {
        return registry.get(id).view();
    }

    @PostMapping("/{id}/start")
    public RoomView start(@PathVariable String id,
                          @RequestHeader("X-Player-Token") String token) {
        Room room = registry.get(id);
        room.start(token);
        // Tell every connected player the game has begun, and deal them their
        // hands. Without this, non-host players stay stuck on the lobby view.
        broadcaster.broadcastState(room);
        broadcaster.sendHandsToAll(room);
        // If the first seat is a bot, drive their turn(s) immediately.
        gameFlow.driveBots(room);
        return room.view();
    }

    @PostMapping("/{id}/bot")
    @ResponseStatus(HttpStatus.CREATED)
    public RoomView addBot(@PathVariable String id,
                           @RequestHeader("X-Player-Token") String token) {
        Room room = registry.get(id);
        String requesterId = room.playerIdForToken(token);
        if (requesterId == null || !requesterId.equals(room.hostId())) {
            throw new RoomConflictException("only the host can add bots");
        }
        Room.SeatedPlayer bot = room.joinAsBot();
        botRegistry.register(id, bot.playerId());
        // Reflect the new seat to everyone in the lobby immediately.
        broadcaster.broadcastState(room);
        return room.view();
    }

    /** Maps the lobby difficulty selection onto the opening-minimum rules. */
    private RuleSet applyDifficulty(RuleSet rules, String difficulty) {
        if (difficulty == null) return rules;
        return switch (difficulty.toUpperCase()) {
            case "EASY" ->
                    rules.toBuilder().openingMinimum(51).openingMode(OpeningMode.FIXED).build();
            case "MEDIUM" ->
                    rules.toBuilder().openingMinimum(51).openingMode(OpeningMode.INCREMENTAL).build();
            case "HARD" ->
                    rules.toBuilder().openingMinimum(71).openingMode(OpeningMode.INCREMENTAL).build();
            default -> rules;
        };
    }

    @ExceptionHandler(RoomNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> handleNotFound(RoomNotFoundException ex) {
        return Map.of("error", ex.getMessage());
    }

    @ExceptionHandler({RoomConflictException.class, IllegalArgumentException.class})
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> handleConflict(RuntimeException ex) {
        return Map.of("error", ex.getMessage());
    }
}
