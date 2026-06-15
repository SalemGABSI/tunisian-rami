package com.tunisianrami.ws;

import com.tunisianrami.engine.Card;
import com.tunisianrami.engine.DrawSource;
import com.tunisianrami.engine.Game;
import com.tunisianrami.engine.MoveResult;
import com.tunisianrami.engine.Round;
import com.tunisianrami.engine.TurnPhase;
import com.tunisianrami.web.BotRegistry;
import com.tunisianrami.web.Room;
import com.tunisianrami.web.RoomStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Trivial bot: draws from the stock and discards the first card the rules will
 * accept (skipping jokers and meld-fitting cards where possible). It never melds,
 * so it mostly just keeps rounds moving for testing with fewer than 2 humans.
 *
 * <p>This class only mutates the {@link Round}; broadcasting and round-end
 * scheduling are handled by {@link GameFlow}.
 */
@Service
public class BotPlayer {

    private final BotRegistry botRegistry;

    public BotPlayer(BotRegistry botRegistry) {
        this.botRegistry = botRegistry;
    }

    /** True if it is currently a bot's turn in an active round. */
    public boolean isBotTurn(Room room) {
        if (room.status() != RoomStatus.IN_GAME) return false;
        Game game = room.game();
        if (game == null) return false;
        Round round = game.currentRound();
        if (round == null || round.isOver()) return false;
        return botRegistry.isBot(room.id(), round.currentPlayer().id());
    }

    /**
     * Plays one full bot turn (draw + discard). Returns the discard
     * {@link MoveResult} (so callers can detect a round ending), or {@code null}
     * if the bot could not act.
     */
    public MoveResult playTurn(Room room) {
        Round round = room.game().currentRound();
        String botId = round.currentPlayer().id();

        if (round.phase() == TurnPhase.AWAITING_DRAW) {
            round.draw(botId, DrawSource.STOCK);
        }
        if (round.phase() != TurnPhase.AWAITING_DISCARD) {
            return null;
        }

        // Snapshot candidate ids first (discarding mutates the hand). Jokers
        // can't be discarded and some cards may be rejected by the playable-card
        // rule, so try candidates until one is accepted.
        List<String> candidates = new ArrayList<>();
        for (Card c : round.currentPlayer().hand()) {
            if (!c.isJoker()) candidates.add(c.id());
        }
        MoveResult mr = null;
        for (String id : candidates) {
            mr = round.discard(botId, id);
            if (mr.ok()) break;
        }
        return mr;
    }
}
