package com.tunisianrami.ws;

import com.tunisianrami.engine.MoveResult;
import com.tunisianrami.engine.Round;
import com.tunisianrami.web.Room;
import com.tunisianrami.web.RoomNotFoundException;
import com.tunisianrami.web.RoomRegistry;
import com.tunisianrami.web.RoomStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.security.Principal;

/**
 * Gameplay over STOMP. Every handler:
 * <ol>
 *   <li>validates the principal matches the path's {@code roomId},</li>
 *   <li>re-checks turn / phase / legality via {@link Round},</li>
 *   <li>broadcasts {@link GameStateView} and refreshes every player's hand,</li>
 *   <li>on round end, drives {@link Room#completeRound()} forward.</li>
 * </ol>
 *
 * Errors return on {@code /user/queue/error}; state never reaches the wrong
 * client because all hand writes are addressed to {@code /user/{playerId}/...}.
 */
@Controller
public class GameMessageController {

    private static final Logger log = LoggerFactory.getLogger(GameMessageController.class);

    private final RoomRegistry registry;
    private final GameBroadcaster broadcaster;
    private final GameFlow gameFlow;

    public GameMessageController(RoomRegistry registry,
                                 GameBroadcaster broadcaster,
                                 GameFlow gameFlow) {
        this.registry = registry;
        this.broadcaster = broadcaster;
        this.gameFlow = gameFlow;
    }

    @MessageMapping("/room/{roomId}/draw")
    public void onDraw(@DestinationVariable String roomId,
                       @Payload MoveRequests.DrawRequest req,
                       Principal user) {
        StompPrincipal p = principal(user);
        if (!authorize(p, roomId)) return;
        Room room = registry.get(roomId);
        if (!ensureInGame(room, p)) return;

        MoveResult r = room.game().currentRound().draw(p.playerId(), req.source());
        deliver(room, p, r);
    }

    @MessageMapping("/room/{roomId}/meld")
    public void onMeld(@DestinationVariable String roomId,
                      @Payload MoveRequests.MeldRequest req,
                      Principal user) {
        StompPrincipal p = principal(user);
        if (!authorize(p, roomId)) return;
        Room room = registry.get(roomId);
        if (!ensureInGame(room, p)) return;

        MoveResult r = room.game().currentRound().meld(p.playerId(), req.combinations());
        deliver(room, p, r);
    }

    @MessageMapping("/room/{roomId}/layoff")
    public void onLayoff(@DestinationVariable String roomId,
                        @Payload MoveRequests.LayoffRequest req,
                        Principal user) {
        StompPrincipal p = principal(user);
        if (!authorize(p, roomId)) return;
        Room room = registry.get(roomId);
        if (!ensureInGame(room, p)) return;

        MoveResult r = room.game().currentRound()
                .layoff(p.playerId(), req.meldId(), req.cardIds());
        deliver(room, p, r);
    }

    @MessageMapping("/room/{roomId}/jokerSwap")
    public void onJokerSwap(@DestinationVariable String roomId,
                           @Payload MoveRequests.JokerSwapRequest req,
                           Principal user) {
        StompPrincipal p = principal(user);
        if (!authorize(p, roomId)) return;
        Room room = registry.get(roomId);
        if (!ensureInGame(room, p)) return;

        MoveResult r = room.game().currentRound()
                .jokerSwap(p.playerId(), req.meldId(), req.jokerIndex(), req.cardId());
        deliver(room, p, r);
    }

    @MessageMapping("/room/{roomId}/discard")
    public void onDiscard(@DestinationVariable String roomId,
                         @Payload MoveRequests.DiscardRequest req,
                         Principal user) {
        StompPrincipal p = principal(user);
        if (!authorize(p, roomId)) return;
        Room room = registry.get(roomId);
        if (!ensureInGame(room, p)) return;

        MoveResult r = room.game().currentRound().discard(p.playerId(), req.cardId());
        deliver(room, p, r);
    }

    @MessageMapping("/room/{roomId}/message")
    public void onMessage(@DestinationVariable String roomId,
                          @Payload MoveRequests.MessageRequest req,
                          Principal user) {
        StompPrincipal p = principal(user);
        if (!authorize(p, roomId)) return;
        Room room = registry.get(roomId);
        String text = req.text() == null ? "" : req.text().strip();
        if (text.isEmpty()) return;
        if (text.length() > 80) text = text.substring(0, 80); // keep it a quick message
        // Only accept a safe bare voice-clip filename (no path traversal).
        String sound = req.sound();
        if (sound != null && !sound.matches("[A-Za-z0-9._-]+\\.(mp3|wav|ogg|m4a)")) {
            sound = null;
        }
        broadcaster.broadcastChat(roomId,
                new ChatMessage(p.playerId(), room.nicknameOf(p.playerId()), text, sound));
    }

    @MessageMapping("/room/{roomId}/undoDraw")
    public void onUndoDraw(@DestinationVariable String roomId, Principal user) {
        StompPrincipal p = principal(user);
        if (!authorize(p, roomId)) return;
        Room room = registry.get(roomId);
        if (!ensureInGame(room, p)) return;

        MoveResult r = room.game().currentRound().undoDraw(p.playerId());
        deliver(room, p, r);
    }

    /** Re-send the current state + this player's hand. For reconnection. */
    @MessageMapping("/room/{roomId}/resync")
    public void onResync(@DestinationVariable String roomId, Principal user) {
        StompPrincipal p = principal(user);
        if (!authorize(p, roomId)) {
            log.warn("resync rejected: principal={} expected room={}", p, roomId);
            return;
        }
        Room room;
        try {
            room = registry.get(roomId);
        } catch (RoomNotFoundException e) {
            broadcaster.sendError(p.playerId(), e.getMessage());
            return;
        }
        log.debug("resync: sending state to user={} status={}", p.playerId(), room.status());
        broadcaster.sendStateToUser(room, p.playerId());
        if (room.game() != null) {
            for (var ps : room.game().players()) {
                if (ps.id().equals(p.playerId())) {
                    broadcaster.sendHand(room, ps);
                    break;
                }
            }
        }
    }

    @MessageMapping("/room/{roomId}/leave")
    public void onLeave(@DestinationVariable String roomId, Principal user) {
        // MVP: leaving while in-game just severs the user's view. Game state
        // is unchanged; the player can rejoin via STOMP CONNECT + resync using
        // their token. Lobby leaves are not implemented yet (the player can
        // simply close the tab before /start).
        StompPrincipal p = principal(user);
        if (p == null) return;
        // No-op for now; logs could be added later.
    }

    // -- helpers ------------------------------------------------------------

    private StompPrincipal principal(Principal user) {
        return user instanceof StompPrincipal sp ? sp : null;
    }

    private boolean authorize(StompPrincipal p, String roomId) {
        if (p == null) return false;
        if (!p.roomId().equals(roomId)) {
            broadcaster.sendError(p.playerId(), "room mismatch");
            return false;
        }
        return true;
    }

    private boolean ensureInGame(Room room, StompPrincipal p) {
        if (room.status() != RoomStatus.IN_GAME) {
            broadcaster.sendError(p.playerId(), "game is not in progress");
            return false;
        }
        if (room.game() == null || room.game().currentRound() == null) {
            broadcaster.sendError(p.playerId(), "no active round");
            return false;
        }
        return true;
    }

    private void deliver(Room room, StompPrincipal p, MoveResult result) {
        gameFlow.afterMove(room, p.playerId(), result);
    }
}
