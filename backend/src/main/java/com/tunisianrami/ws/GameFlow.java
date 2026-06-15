package com.tunisianrami.ws;

import com.tunisianrami.engine.MoveResult;
import com.tunisianrami.web.Room;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Orchestrates everything that happens after a move is applied to a {@link Room}:
 * broadcasting public state and private hands, driving consecutive bot turns,
 * and — crucially — pausing {@value #ROUND_END_PAUSE_SECONDS}s at the end of a
 * round so every client can show the standings before the next round is dealt.
 */
@Service
public class GameFlow {

    private static final Logger log = LoggerFactory.getLogger(GameFlow.class);
    public static final int ROUND_END_PAUSE_SECONDS = 8;

    private final GameBroadcaster broadcaster;
    private final BotPlayer botPlayer;
    private final TaskScheduler scheduler;

    public GameFlow(GameBroadcaster broadcaster, BotPlayer botPlayer, TaskScheduler scheduler) {
        this.broadcaster = broadcaster;
        this.botPlayer = botPlayer;
        this.scheduler = scheduler;
    }

    /** Apply the outcome of a human move and continue the game flow. */
    public void afterMove(Room room, String actingPlayerId, MoveResult result) {
        if (!result.ok()) {
            log.info("move rejected for player={} reason={}", actingPlayerId, result.error());
            broadcaster.sendError(actingPlayerId, result.error());
            return;
        }
        broadcaster.broadcastState(room);
        broadcaster.sendHandsToAll(room);
        if (result.roundEnded()) {
            scheduleRoundAdvance(room);
            return;
        }
        driveBots(room);
    }

    /** Run consecutive bot turns until a human is up, the round ends, or a bot stalls. */
    public void driveBots(Room room) {
        int safety = 200;
        while (safety-- > 0 && botPlayer.isBotTurn(room)) {
            MoveResult mr = botPlayer.playTurn(room);
            broadcaster.broadcastState(room);
            broadcaster.sendHandsToAll(room);
            if (mr != null && mr.roundEnded()) {
                scheduleRoundAdvance(room);
                return;
            }
            if (mr == null || !mr.ok()) {
                return; // bot could not act — stop to avoid spinning
            }
        }
    }

    /**
     * The current round is over: the round-over state (with standings) has just
     * been broadcast. After the pause, complete the round and either deal the
     * next one or finish the game, broadcasting the result.
     */
    private void scheduleRoundAdvance(Room room) {
        scheduler.schedule(() -> {
            try {
                boolean gameEnded = room.completeRound();
                broadcaster.broadcastState(room);
                broadcaster.sendHandsToAll(room);
                if (!gameEnded) {
                    driveBots(room);
                }
            } catch (Exception ex) {
                log.warn("round advance failed for room {}: {}", room.id(), ex.toString());
            }
        }, Instant.now().plus(ROUND_END_PAUSE_SECONDS, ChronoUnit.SECONDS));
    }
}
