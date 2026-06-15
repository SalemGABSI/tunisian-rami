package com.tunisianrami.ws;

import com.tunisianrami.engine.DrawSource;
import com.tunisianrami.engine.RuleSet;
import com.tunisianrami.web.Room;
import com.tunisianrami.web.RoomRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class GameMessageControllerTest {

    private RoomRegistry registry;
    private com.tunisianrami.web.BotRegistry botRegistry;
    private SimpMessagingTemplate template;
    private GameBroadcaster broadcaster;
    private GameFlow gameFlow;
    private GameMessageController controller;

    @BeforeEach
    void setUp() {
        registry = new RoomRegistry();
        botRegistry = new com.tunisianrami.web.BotRegistry();
        template = mock(SimpMessagingTemplate.class);
        broadcaster = new GameBroadcaster(template);
        BotPlayer botPlayer = new BotPlayer(botRegistry);
        // Synchronous scheduler stand-in: run scheduled round-advance tasks
        // immediately so tests don't have to wait the real 8s pause.
        org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler sched =
                new org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler();
        sched.setPoolSize(1);
        sched.initialize();
        gameFlow = new GameFlow(broadcaster, botPlayer, sched);
        controller = new GameMessageController(registry, broadcaster, gameFlow);
    }

    private Room startTwoPlayerGame() {
        Room room = registry.create(RuleSet.defaults(), "Alice");
        room.join("Bob");
        room.start(room.tokenForPlayer(room.hostId()));
        return room;
    }

    @Test
    void drawRoutesToCurrentPlayerAndBroadcasts() {
        Room room = startTwoPlayerGame();
        String currentId = room.game().currentRound().currentPlayer().id();
        StompPrincipal me = new StompPrincipal(currentId, room.id());

        controller.onDraw(room.id(), new MoveRequests.DrawRequest(DrawSource.STOCK), me);

        // a state broadcast + private hand per player
        verify(template, times(1)).convertAndSend(eq("/topic/room/" + room.id() + "/state"), any(Object.class));
        verify(template, times(2)).convertAndSendToUser(anyString(), eq("/queue/hand"), any(PrivateHandView.class));
        verify(template, never()).convertAndSendToUser(anyString(), eq("/queue/error"), any());
    }

    @Test
    void drawByWrongPlayerSurfacesError() {
        Room room = startTwoPlayerGame();
        String currentId = room.game().currentRound().currentPlayer().id();
        String otherId = room.game().players().stream()
                .filter(p -> !p.id().equals(currentId))
                .findFirst().orElseThrow().id();
        StompPrincipal wrong = new StompPrincipal(otherId, room.id());

        controller.onDraw(room.id(), new MoveRequests.DrawRequest(DrawSource.STOCK), wrong);

        verify(template).convertAndSendToUser(eq(otherId), eq("/queue/error"), any(ErrorMessage.class));
        verify(template, never()).convertAndSend(anyString(), any(Object.class));
    }

    @Test
    void roomMismatchIsRejected() {
        Room room = startTwoPlayerGame();
        String currentId = room.game().currentRound().currentPlayer().id();
        StompPrincipal wrongRoom = new StompPrincipal(currentId, "OTHER-ROOM");

        controller.onDraw(room.id(), new MoveRequests.DrawRequest(DrawSource.STOCK), wrongRoom);

        verify(template).convertAndSendToUser(eq(currentId), eq("/queue/error"), any(ErrorMessage.class));
    }

    @Test
    void resyncSendsStateAndHandToCallerOnly() {
        Room room = startTwoPlayerGame();
        String currentId = room.game().currentRound().currentPlayer().id();
        StompPrincipal me = new StompPrincipal(currentId, room.id());

        controller.onResync(room.id(), me);

        verify(template).convertAndSendToUser(eq(currentId), eq("/queue/state"), any(GameStateView.class));
        verify(template).convertAndSendToUser(eq(currentId), eq("/queue/hand"), any(PrivateHandView.class));
        // No public broadcast on resync.
        verify(template, never()).convertAndSend(anyString(), any(Object.class));
    }
}
