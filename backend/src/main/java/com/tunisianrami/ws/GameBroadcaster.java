package com.tunisianrami.ws;

import com.tunisianrami.engine.PlayerState;
import com.tunisianrami.web.Room;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

/**
 * Single chokepoint for outbound STOMP traffic. Every state-changing handler
 * goes through here so we can audit precisely what leaves the server: public
 * state on {@code /topic/room/{id}/state}, private hands on
 * {@code /user/queue/hand}, errors on {@code /user/queue/error}.
 */
@Service
public class GameBroadcaster {

    private final SimpMessagingTemplate template;

    public GameBroadcaster(SimpMessagingTemplate template) {
        this.template = template;
    }

    public void broadcastState(Room room) {
        GameStateView state = GameStateView.from(room);
        template.convertAndSend("/topic/room/" + room.id() + "/state", state);
    }

    /**
     * Sends every player their (and only their) hand. Called after any move
     * that mutates a hand. The {@code /user/...} prefix means each player only
     * receives the destination they're subscribed to.
     */
    public void sendHandsToAll(Room room) {
        if (room.game() == null) return;
        for (PlayerState p : room.game().players()) {
            sendHand(room, p);
        }
    }

    public void sendHand(Room room, PlayerState player) {
        PrivateHandView hand = PrivateHandView.from(room.id(), player);
        template.convertAndSendToUser(player.id(), "/queue/hand", hand);
    }

    public void sendStateToUser(Room room, String playerId) {
        GameStateView state = GameStateView.from(room);
        template.convertAndSendToUser(playerId, "/queue/state", state);
    }

    public void sendError(String playerId, String reason) {
        template.convertAndSendToUser(playerId, "/queue/error", new ErrorMessage(reason));
    }

    /** Broadcast a quick chat message to everyone in the room. */
    public void broadcastChat(String roomId, ChatMessage message) {
        template.convertAndSend("/topic/room/" + roomId + "/messages", message);
    }
}
