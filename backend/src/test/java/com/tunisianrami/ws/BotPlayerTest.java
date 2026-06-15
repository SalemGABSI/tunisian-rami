package com.tunisianrami.ws;

import com.tunisianrami.engine.DrawSource;
import com.tunisianrami.engine.RuleSet;
import com.tunisianrami.engine.TurnPhase;
import com.tunisianrami.web.BotRegistry;
import com.tunisianrami.web.Room;
import com.tunisianrami.web.RoomRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BotPlayerTest {

    private RoomRegistry registry;
    private BotRegistry botRegistry;
    private BotPlayer botPlayer;

    @BeforeEach
    void setUp() {
        registry = new RoomRegistry();
        botRegistry = new BotRegistry();
        botPlayer = new BotPlayer(botRegistry);
    }

    @Test
    void botPlaysItsOwnTurnWhenItComesAround() {
        Room room = registry.create(RuleSet.defaults(), "Alice");
        Room.SeatedPlayer bot = room.joinAsBot();
        botRegistry.register(room.id(), bot.playerId());
        room.start(room.tokenForPlayer(room.hostId()));

        // Round starts on Alice (host, not a bot). Drive Alice's turn manually so
        // it becomes the bot's turn.
        String aliceId = room.hostId();
        var round = room.game().currentRound();
        round.draw(aliceId, DrawSource.STOCK);
        round.discard(aliceId, round.currentPlayer().hand().get(0).id());

        assertTrue(botPlayer.isBotTurn(room));
        botPlayer.playTurn(room);
        // After the bot's turn, it should be Alice's turn awaiting draw again.
        assertEquals(aliceId, round.currentPlayer().id());
        assertEquals(TurnPhase.AWAITING_DRAW, round.phase());
    }

    @Test
    void isBotTurnFalseWhenHumanIsUp() {
        Room room = registry.create(RuleSet.defaults(), "Alice");
        room.join("Bob");
        room.start(room.tokenForPlayer(room.hostId()));
        assertFalse(botPlayer.isBotTurn(room));
    }

    @Test
    void registryTracksBotsPerRoom() {
        botRegistry.register("R1", "p-bot-1");
        botRegistry.register("R1", "p-bot-2");
        botRegistry.register("R2", "p-bot-3");
        assertTrue(botRegistry.isBot("R1", "p-bot-1"));
        assertTrue(botRegistry.isBot("R2", "p-bot-3"));
        assertFalse(botRegistry.isBot("R1", "p-bot-3"));
        assertEquals(2, botRegistry.botCount("R1"));
    }
}
