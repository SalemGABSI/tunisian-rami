package com.tunisianrami.engine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * State machine for one round of Tunisian Rami. All moves are guarded by turn
 * order, phase, and rule compliance; an illegal move returns a failing
 * {@link MoveResult} and leaves state unchanged.
 *
 * <p>{@code Round} is framework-free and deterministic when a shuffle seed is
 * supplied. The orchestration of multiple rounds, end-game detection, and score
 * carry-over lives in {@link Game}.
 */
public final class Round {

    private final RuleSet rules;
    private final List<PlayerState> players;
    private final Deque<Card> stock = new ArrayDeque<>();
    private final Deque<Card> discardPile = new ArrayDeque<>();
    private final LinkedHashMap<String, TableMeld> melds = new LinkedHashMap<>();
    private final Map<String, Set<String>> pendingSwapJokers = new HashMap<>();

    private int currentPlayerIndex = 0;
    private TurnPhase phase = TurnPhase.AWAITING_DRAW;
    private String winnerId;
    private boolean ramiSecApplies;
    private int nextMeldOrdinal = 1;
    private boolean activePlayerWasOpenedAtTurnStart;
    private String takenDiscardCardId;   // card drawn from the discard pile this turn
    private boolean playedThisTurn;      // melded / laid off / swapped since drawing
    private int roundNumber = 1;         // 1-based; drives the incremental opening minimum
    private final long seedForReshuffle;

    private Round(RuleSet rules, List<PlayerState> players, long seedForReshuffle) {
        this.rules = rules;
        this.players = players;
        this.seedForReshuffle = seedForReshuffle;
        for (PlayerState p : players) pendingSwapJokers.put(p.id(), new HashSet<>());
    }

    /**
     * Test-only entry point: builds a round from a fully prepared deal so unit
     * tests can drive specific scenarios without relying on shuffle order.
     * Each player must already hold their target hand; {@code stockTopToBottom}
     * lists draw-pile cards from the top down.
     */
    static Round createForTest(RuleSet rules,
                               List<PlayerState> playersWithHands,
                               Card discardTop,
                               List<Card> stockTopToBottom) {
        Round r = new Round(rules, playersWithHands, 0L);
        r.discardPile.push(Objects.requireNonNull(discardTop, "discardTop"));
        for (int i = stockTopToBottom.size() - 1; i >= 0; i--) {
            r.stock.push(stockTopToBottom.get(i));
        }
        r.activePlayerWasOpenedAtTurnStart = playersWithHands.get(0).opened();
        return r;
    }

    /** Builds round 1, deals hands, and flips the first discard card. */
    public static Round start(RuleSet rules, List<PlayerState> players, long shuffleSeed) {
        return start(rules, players, shuffleSeed, 1);
    }

    /**
     * Builds a round for the given 1-based round number (used to compute the
     * incremental opening minimum), deals hands, and flips the first discard.
     */
    public static Round start(RuleSet rules, List<PlayerState> players, long shuffleSeed, int roundNumber) {
        if (players.size() < rules.minPlayers() || players.size() > rules.maxPlayers()) {
            throw new IllegalArgumentException("player count outside rules range");
        }
        for (PlayerState p : players) p.resetForNewRound();
        Round round = new Round(rules, players, shuffleSeed);
        round.roundNumber = roundNumber;
        List<Card> deck = Deck.shuffled(shuffleSeed);
        int idx = 0;
        for (int h = 0; h < rules.handSize(); h++) {
            for (PlayerState p : players) {
                p.addToHand(deck.get(idx++));
            }
        }
        round.discardPile.push(deck.get(idx++));
        while (idx < deck.size()) round.stock.push(deck.get(idx++));
        round.activePlayerWasOpenedAtTurnStart = players.get(0).opened();
        return round;
    }

    // ---- accessors ---------------------------------------------------------

    public RuleSet rules() { return rules; }
    public List<PlayerState> players() { return Collections.unmodifiableList(players); }
    public PlayerState currentPlayer() { return players.get(currentPlayerIndex); }
    public int currentPlayerIndex() { return currentPlayerIndex; }
    public TurnPhase phase() { return phase; }
    public int stockCount() { return stock.size(); }
    public Card discardTop() { return discardPile.peek(); }
    public int discardCount() { return discardPile.size(); }
    public List<TableMeld> melds() { return List.copyOf(melds.values()); }
    public TableMeld meld(String id) { return melds.get(id); }
    public String winnerId() { return winnerId; }
    public boolean isOver() { return winnerId != null; }
    public boolean ramiSecApplied() { return ramiSecApplies; }

    public PlayerState player(String id) {
        for (PlayerState p : players) if (p.id().equals(id)) return p;
        return null;
    }

    // ---- moves -------------------------------------------------------------

    public MoveResult draw(String playerId, DrawSource source) {
        MoveResult guard = guardActiveTurn(playerId, TurnPhase.AWAITING_DRAW);
        if (guard != null) return guard;
        PlayerState player = currentPlayer();
        switch (source) {
            case STOCK -> {
                if (stock.isEmpty()) reshuffleDiscardIntoStock();
                if (stock.isEmpty()) return MoveResult.fail("stock is empty");
                player.addToHand(stock.pop());
                takenDiscardCardId = null;
            }
            case DISCARD -> {
                if (discardPile.isEmpty()) return MoveResult.fail("discard pile is empty");
                Card taken = discardPile.pop();
                player.addToHand(taken);
                takenDiscardCardId = taken.id();
            }
        }
        playedThisTurn = false;
        phase = TurnPhase.AWAITING_DISCARD;
        return MoveResult.success();
    }

    /**
     * Undo a draw taken from the discard pile: returns the card to the top of
     * the discard pile and reverts to the draw phase. Allowed only for a
     * discard-pile draw, before any meld / lay-off / joker-swap this turn.
     */
    public MoveResult undoDraw(String playerId) {
        MoveResult guard = guardActiveTurn(playerId, TurnPhase.AWAITING_DISCARD);
        if (guard != null) return guard;
        if (takenDiscardCardId == null) {
            return MoveResult.fail("nothing to undo (you did not take from the discard pile)");
        }
        if (playedThisTurn) {
            return MoveResult.fail("cannot undo after melding or laying off this turn");
        }
        PlayerState player = currentPlayer();
        if (!player.handContains(takenDiscardCardId)) {
            return MoveResult.fail("the taken card is no longer in your hand");
        }
        Card card = player.removeFromHand(takenDiscardCardId);
        discardPile.push(card);
        takenDiscardCardId = null;
        phase = TurnPhase.AWAITING_DRAW;
        return MoveResult.success();
    }

    /** True if the current player may still undo a discard-pile draw. */
    public boolean canUndoDraw() {
        return takenDiscardCardId != null
                && !playedThisTurn
                && phase == TurnPhase.AWAITING_DISCARD
                && currentPlayer().handContains(takenDiscardCardId);
    }

    public MoveResult meld(String playerId, List<List<String>> combinationsByCardIds) {
        MoveResult guard = guardActiveTurn(playerId, TurnPhase.AWAITING_DISCARD);
        if (guard != null) return guard;
        PlayerState player = currentPlayer();
        if (combinationsByCardIds == null || combinationsByCardIds.isEmpty()) {
            return MoveResult.fail("no combinations supplied");
        }

        // Resolve card ids, ensuring no card is used twice in this call.
        Set<String> seenIds = new HashSet<>();
        List<List<Card>> resolved = new ArrayList<>();
        for (List<String> ids : combinationsByCardIds) {
            List<Card> cards = new ArrayList<>();
            for (String id : ids) {
                if (!seenIds.add(id)) return MoveResult.fail("card " + id + " used twice in one play");
                if (!player.handContains(id)) return MoveResult.fail("card " + id + " not in hand");
                cards.add(findInHand(player, id));
            }
            resolved.add(cards);
        }

        // Validate each combination.
        List<Combination> validated = new ArrayList<>();
        for (List<Card> cards : resolved) {
            Combinations.Result r = Combinations.analyze(cards, rules);
            if (!r.valid()) return MoveResult.fail("invalid combination: " + r.error());
            validated.add(r.combination());
        }

        if (player.handSize() - seenIds.size() < 1) {
            return MoveResult.fail("must keep at least one card to discard");
        }

        // Opening minimum applies if this play would be the player's first meld.
        if (!player.opened()) {
            int sum = 0;
            for (Combination c : validated) sum += c.meldValue(rules);
            int required = rules.openingMinimumForRound(roundNumber);
            if (sum < required) {
                return MoveResult.fail("first meld must total at least " +
                        required + " (got " + sum + ")");
            }
        }

        // Commit: remove cards from hand and place melds on the table.
        for (String id : seenIds) player.removeFromHand(id);
        for (Combination c : validated) {
            String meldId = "m" + (nextMeldOrdinal++);
            melds.put(meldId, new TableMeld(meldId, playerId, c));
        }
        player.markOpened();
        playedThisTurn = true;
        return MoveResult.success();
    }

    public MoveResult layoff(String playerId, String meldId, List<String> cardIds) {
        MoveResult guard = guardActiveTurn(playerId, TurnPhase.AWAITING_DISCARD);
        if (guard != null) return guard;
        PlayerState player = currentPlayer();
        if (!player.opened()) {
            return MoveResult.fail("must open before laying off");
        }
        TableMeld meld = melds.get(meldId);
        if (meld == null) return MoveResult.fail("unknown meld " + meldId);
        if (!meld.ownerId().equals(playerId) && !rules.allowLayoffOnOpponents()) {
            return MoveResult.fail("lay-off onto opponents' melds is not allowed");
        }
        if (cardIds == null || cardIds.isEmpty()) {
            return MoveResult.fail("no cards to lay off");
        }

        Set<String> uniq = new HashSet<>();
        List<Card> newCards = new ArrayList<>();
        for (String id : cardIds) {
            if (!uniq.add(id)) return MoveResult.fail("card " + id + " used twice in one play");
            if (!player.handContains(id)) return MoveResult.fail("card " + id + " not in hand");
            newCards.add(findInHand(player, id));
        }

        if (player.handSize() - uniq.size() < 1) {
            return MoveResult.fail("must keep at least one card to discard");
        }

        List<Card> composite = new ArrayList<>(meld.combination().cards());
        composite.addAll(newCards);
        Combinations.Result r = switch (meld.combination().type()) {
            case SEQUENCE -> Combinations.analyzeSequence(composite, rules);
            case SET -> Combinations.analyzeSet(composite, rules);
        };
        if (!r.valid()) return MoveResult.fail("lay-off invalid: " + r.error());

        for (String id : uniq) player.removeFromHand(id);
        melds.put(meldId, meld.withCombination(r.combination()));
        playedThisTurn = true;
        return MoveResult.success();
    }

    public MoveResult jokerSwap(String playerId, String meldId, int jokerIndex, String swapCardId) {
        MoveResult guard = guardActiveTurn(playerId, TurnPhase.AWAITING_DISCARD);
        if (guard != null) return guard;
        if (!rules.allowJokerSwap()) return MoveResult.fail("joker-swap disabled by rules");

        PlayerState player = currentPlayer();
        TableMeld meld = melds.get(meldId);
        if (meld == null) return MoveResult.fail("unknown meld " + meldId);
        List<Card> meldCards = meld.combination().cards();
        if (jokerIndex < 0 || jokerIndex >= meldCards.size()) {
            return MoveResult.fail("jokerIndex out of range");
        }
        Card joker = meldCards.get(jokerIndex);
        if (!joker.isJoker()) return MoveResult.fail("card at jokerIndex is not a joker");
        if (!player.handContains(swapCardId)) return MoveResult.fail("swap card not in hand");
        Card swapCard = findInHand(player, swapCardId);
        if (swapCard.isJoker()) return MoveResult.fail("cannot swap a joker for a joker");

        List<Card> rebuilt = new ArrayList<>(meldCards);
        rebuilt.set(jokerIndex, swapCard);
        Combinations.Result r = switch (meld.combination().type()) {
            case SEQUENCE -> Combinations.analyzeSequence(rebuilt, rules);
            case SET -> Combinations.analyzeSet(rebuilt, rules);
        };
        if (!r.valid()) return MoveResult.fail("swap-in card does not fit the joker's slot: " + r.error());

        player.removeFromHand(swapCardId);
        player.addToHand(joker);
        pendingSwapJokers.get(playerId).add(joker.id());
        melds.put(meldId, meld.withCombination(r.combination()));
        playedThisTurn = true;
        return MoveResult.success();
    }

    public MoveResult discard(String playerId, String cardId) {
        MoveResult guard = guardActiveTurn(playerId, TurnPhase.AWAITING_DISCARD);
        if (guard != null) return guard;
        PlayerState player = currentPlayer();
        if (!player.handContains(cardId)) return MoveResult.fail("card " + cardId + " not in hand");

        // Jokers are too valuable to throw away — they may never be discarded.
        if (rules.forbidDiscardingJoker() && findInHand(player, cardId).isJoker()) {
            return MoveResult.fail("jokers cannot be discarded");
        }

        // Any joker freed via joker-swap this turn must be played before discarding.
        Set<String> pending = pendingSwapJokers.get(playerId);
        for (String jokerId : pending) {
            if (player.handContains(jokerId)) {
                return MoveResult.fail("a joker freed by swap this turn must be played before discarding");
            }
        }

        // A card drawn from the discard pile must be played (melded / laid off)
        // this turn — it cannot simply be discarded again.
        if (rules.mustPlayTakenDiscard()
                && takenDiscardCardId != null
                && player.handContains(takenDiscardCardId)) {
            if (cardId.equals(takenDiscardCardId)) {
                return MoveResult.fail("you must play the card you drew from the discard pile");
            }
            // It is still allowed to discard a different card only if the taken
            // card has already been played; here it is still in hand, so block.
            return MoveResult.fail("you must play the card you drew from the discard pile before discarding");
        }

        // You may not throw away a card that fits a meld on the table *if* you
        // have another card you could discard instead. This applies to everyone
        // (whether or not they have opened) so useful cards aren't fed to the
        // pile, but it never deadlocks: with no safe alternative the discard is
        // allowed. The last card is also exempt so a player can always go out.
        if (rules.forbidDiscardingPlayable()
                && player.handSize() > 1
                && cardFitsAnyMeld(findInHand(player, cardId))
                && hasNonFittingDiscard(player, cardId)) {
            return MoveResult.fail("that card fits a table meld; discard a card that doesn't (or play it)");
        }

        Card discarded = player.removeFromHand(cardId);
        discardPile.push(discarded);
        pending.clear();

        if (player.handSize() == 0) {
            handleWin(player);
            return MoveResult.roundOver();
        }

        advanceTurn();
        return MoveResult.success();
    }

    // ---- internals ---------------------------------------------------------

    private MoveResult guardActiveTurn(String playerId, TurnPhase expected) {
        if (isOver()) return MoveResult.fail("round is over");
        if (!currentPlayer().id().equals(playerId)) {
            return MoveResult.fail("not your turn");
        }
        if (phase != expected) return MoveResult.fail("wrong phase, expected " + expected);
        return null;
    }

    private Card findInHand(PlayerState player, String cardId) {
        for (Card c : player.hand()) if (c.id().equals(cardId)) return c;
        throw new IllegalStateException("card " + cardId + " not in hand");
    }

    /**
     * True if {@code card} could be legally laid off onto, or used to swap a
     * joker in, any meld currently on the table. Used to forbid discarding a
     * card the player ought to play instead.
     */
    /**
     * True if the player holds some other (non-joker) card that does NOT fit
     * any meld — i.e. a card they could legally discard instead of a fitting one.
     */
    private boolean hasNonFittingDiscard(PlayerState player, String excludeCardId) {
        for (Card c : player.hand()) {
            if (c.id().equals(excludeCardId)) continue;
            if (c.isJoker()) continue;               // jokers can't be discarded
            if (!cardFitsAnyMeld(c)) return true;
        }
        return false;
    }

    private boolean cardFitsAnyMeld(Card card) {
        for (TableMeld meld : melds.values()) {
            // Lay-off: card extends/completes the meld.
            List<Card> composite = new ArrayList<>(meld.combination().cards());
            composite.add(card);
            Combinations.Result layoff = switch (meld.combination().type()) {
                case SEQUENCE -> Combinations.analyzeSequence(composite, rules);
                case SET -> Combinations.analyzeSet(composite, rules);
            };
            if (layoff.valid()) return true;

            // Joker swap: a natural card can replace a joker that sits in the meld.
            if (rules.allowJokerSwap() && !card.isJoker()) {
                List<Card> meldCards = meld.combination().cards();
                for (int i = 0; i < meldCards.size(); i++) {
                    if (!meldCards.get(i).isJoker()) continue;
                    List<Card> rebuilt = new ArrayList<>(meldCards);
                    rebuilt.set(i, card);
                    Combinations.Result swap = switch (meld.combination().type()) {
                        case SEQUENCE -> Combinations.analyzeSequence(rebuilt, rules);
                        case SET -> Combinations.analyzeSet(rebuilt, rules);
                    };
                    if (swap.valid()) return true;
                }
            }
        }
        return false;
    }

    private void advanceTurn() {
        currentPlayerIndex = (currentPlayerIndex + 1) % players.size();
        phase = TurnPhase.AWAITING_DRAW;
        activePlayerWasOpenedAtTurnStart = currentPlayer().opened();
        takenDiscardCardId = null;
        playedThisTurn = false;
        pendingSwapJokers.get(currentPlayer().id()).clear();
    }

    private void handleWin(PlayerState winner) {
        winnerId = winner.id();
        winner.incrementRoundsWon();
        ramiSecApplies = rules.ramiSecBonus() && !activePlayerWasOpenedAtTurnStart;
        int multiplier = ramiSecApplies ? 2 : 1;
        for (PlayerState p : players) {
            if (p == winner) continue;
            // A loser who never opened (melded nothing) takes a flat penalty;
            // a loser who opened pays for the cards still in their hand.
            int penalty = p.opened()
                    ? Scoring.handPenalty(p.hand(), rules) * multiplier
                    : rules.unopenedPenalty();
            p.addPenalty(penalty);
        }
    }

    private void reshuffleDiscardIntoStock() {
        if (discardPile.size() <= 1) return;
        Card top = discardPile.pop();
        List<Card> rest = new ArrayList<>(discardPile);
        discardPile.clear();
        discardPile.push(top);
        Collections.shuffle(rest, new Random(seedForReshuffle ^ 0xDEADBEEFL));
        for (Card c : rest) stock.push(c);
    }
}
