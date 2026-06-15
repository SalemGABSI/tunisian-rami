package com.tunisianrami.ws;

import com.tunisianrami.engine.PlayerSeat;
import com.tunisianrami.engine.RuleSet;
import com.tunisianrami.web.Room;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class GameBroadcasterTest {

    private SimpMessagingTemplate template;
    private GameBroadcaster broadcaster;

    @BeforeEach
    void setUp() {
        template = mock(SimpMessagingTemplate.class);
        broadcaster = new GameBroadcaster(template);
    }

    @Test
    void broadcastStateSendsToTopic() {
        Room room = Room.create("R1", RuleSet.defaults(), "Alice", 7L);
        broadcaster.broadcastState(room);

        ArgumentCaptor<String> dest = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(template).convertAndSend(dest.capture(), payload.capture());
        assertEquals("/topic/room/R1/state", dest.getValue());
    }

    @Test
    void sendErrorAddressesUserQueue() {
        broadcaster.sendError("p-1", "boom");
        verify(template).convertAndSendToUser(
                eq("p-1"),
                eq("/queue/error"),
                eq(new ErrorMessage("boom")));
    }

    @Test
    void sendHandsToAllSendsOncePerPlayer() {
        Room room = Room.create("R2", RuleSet.defaults(), "Alice", 7L);
        room.join("Bob");
        room.start(room.tokenForPlayer(room.hostId()));

        broadcaster.sendHandsToAll(room);
        verify(template, times(2)).convertAndSendToUser(anyString(), eq("/queue/hand"), any(PrivateHandView.class));
    }
}
