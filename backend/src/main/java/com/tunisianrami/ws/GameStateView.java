package com.tunisianrami.ws;

import com.tunisianrami.engine.Game;
import com.tunisianrami.engine.PlayerState;
import com.tunisianrami.engine.Round;
import com.tunisianrami.web.Room;
import com.tunisianrami.web.RoomStatus;

import java.util.ArrayList;
import java.util.List;

/**
 * Public room/game snapshot broadcast on every move. Hand contents are NEVER
 * included; only {@code handSize} per player.
 */
public record GameStateView(
        String roomId,
        RoomStatus status,
        int roundNumber,
        int roundsToPlay,
        int openingMinimum,
        String currentPlayerId,
        String phase,
        CardDto discardTop,
        int stockCount,
        List<TableMeldView> melds,
        List<PlayerPublicView> players,
        String roundWinnerId,
        boolean ramiSecApplied,
        boolean gameOver,
        String overallWinnerId,
        boolean currentCanUndoDraw,
        String hostId) {

    public static GameStateView from(Room room) {
        Game game = room.game();
        List<PlayerPublicView> ps = new ArrayList<>();
        List<TableMeldView> ms = new ArrayList<>();
        String currentPlayerId = null;
        String phase = null;
        CardDto discardTop = null;
        int stockCount = 0;
        int roundNumber = 0;
        String roundWinnerId = null;
        boolean ramiSec = false;
        boolean gameOver = false;
        String overallWinnerId = null;
        boolean canUndoDraw = false;

        if (game != null) {
            roundNumber = game.roundNumber();
            gameOver = game.gameOver();
            overallWinnerId = game.overallWinnerId();
            for (PlayerState p : game.players()) ps.add(PlayerPublicView.from(p));
            Round round = game.currentRound();
            if (round != null) {
                currentPlayerId = round.currentPlayer().id();
                phase = round.phase().name();
                discardTop = CardDto.from(round.discardTop());
                stockCount = round.stockCount();
                for (var meld : round.melds()) ms.add(TableMeldView.from(meld, room.ruleSet()));
                roundWinnerId = round.winnerId();
                ramiSec = round.ramiSecApplied();
                canUndoDraw = round.canUndoDraw();
            }
        } else {
            for (var seat : room.seats()) {
                ps.add(new PlayerPublicView(seat.id(), seat.nickname(), 0, false, 0, 0));
            }
        }

        return new GameStateView(
                room.id(),
                room.status(),
                roundNumber,
                room.ruleSet().roundsToPlay(),
                room.ruleSet().openingMinimumForRound(roundNumber),
                currentPlayerId,
                phase,
                discardTop,
                stockCount,
                ms,
                ps,
                roundWinnerId,
                ramiSec,
                gameOver,
                overallWinnerId,
                canUndoDraw,
                room.hostId());
    }
}
