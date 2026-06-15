import { Injectable, computed, inject, signal } from '@angular/core';
import { Card, ErrorMessage, GameStateView, PrivateHandView } from '../types';
import { SessionService } from './session.service';
import { StompService } from './stomp.service';

/**
 * Single source of truth for the live game view, fed by the STOMP service.
 *
 * The hand keeps a *player-controlled* order (never auto-sorted): existing cards
 * stay where the player put them, freshly drawn cards are appended, and the
 * player can drag to rearrange. {@link recentlyDrawn} flags new cards so the UI
 * can animate them in.
 */
@Injectable({ providedIn: 'root' })
export class GameStore {
  private stomp = inject(StompService);
  private session = inject(SessionService);

  readonly state = signal<GameStateView | null>(null);
  private readonly handById = signal<Map<string, Card>>(new Map());
  /** Player-defined display order of card ids. */
  readonly order = signal<string[]>([]);
  readonly recentlyDrawn = signal<Set<string>>(new Set());
  readonly lastError = signal<string | null>(null);

  readonly selected = signal<Set<string>>(new Set());
  readonly staged = signal<string[][]>([]);

  /** Broadcast quick-message stream (popups for all players). */
  readonly chat$ = this.stomp.messages$;

  readonly me = computed(() => this.session.current()?.playerId ?? null);

  readonly isMyTurn = computed(() => {
    const s = this.state();
    const me = this.me();
    return !!(s && me && s.currentPlayerId === me);
  });

  readonly hand = computed<Card[]>(() => {
    const map = this.handById();
    return this.order().map((id) => map.get(id)).filter((c): c is Card => !!c);
  });

  readonly stagedIds = computed(() => {
    const set = new Set<string>();
    for (const combo of this.staged()) for (const id of combo) set.add(id);
    return set;
  });

  /**
   * Cards optimistically hidden the instant the player plays them (discard /
   * meld / lay-off), so the hand feels responsive even on a slow connection.
   * Cleared when the authoritative hand arrives, or restored if the move is
   * rejected.
   */
  readonly pendingPlayed = signal<Set<string>>(new Set());

  /** Hand in player order, minus staged and optimistically-played cards. */
  readonly availableHand = computed(() => {
    const staged = this.stagedIds();
    const pending = this.pendingPlayed();
    return this.hand().filter((c) => !staged.has(c.id) && !pending.has(c.id));
  });

  constructor() {
    this.stomp.state$.subscribe((s) => this.state.set(s));
    this.stomp.hand$.subscribe((h: PrivateHandView) => this.ingestHand(h.hand));
    this.stomp.error$.subscribe((e: ErrorMessage) => {
      this.lastError.set(e.error);
      // The move was rejected — un-hide any optimistically-played cards.
      this.pendingPlayed.set(new Set());
      this.staged.set([]);
    });
    this.stomp.connected$.subscribe((c) => {
      if (!c) {
        this.lastError.set('disconnected — reconnecting…');
      } else if (this.lastError()?.startsWith('disconnected')) {
        this.lastError.set(null); // clear the stale banner once we're back
      }
    });
  }

  /** Merge a fresh server hand into the player-ordered view. */
  private ingestHand(cards: Card[]): void {
    const map = new Map<string, Card>();
    for (const c of cards) map.set(c.id, c);

    const prevOrder = this.order();
    const present = new Set(map.keys());
    // Keep existing order for cards still in hand…
    const next = prevOrder.filter((id) => present.has(id));
    // …then append newly arrived cards (drawn from stock/discard).
    const known = new Set(next);
    const added: string[] = [];
    for (const c of cards) {
      if (!known.has(c.id)) {
        next.push(c.id);
        added.push(c.id);
      }
    }

    this.handById.set(map);
    this.order.set(next);
    this.recentlyDrawn.set(new Set(added));
    // A fresh hand means a new turn state — clear the workspace.
    this.selected.set(new Set());
    this.staged.set([]);
    this.pendingPlayed.set(new Set()); // authoritative hand supersedes optimism
  }

  /** Optimistically hide cards the player just played (until the server confirms). */
  markPlayed(ids: string[]): void {
    if (ids.length === 0) return;
    const next = new Set(this.pendingPlayed());
    for (const id of ids) next.add(id);
    this.pendingPlayed.set(next);
  }

  clearError(): void {
    this.lastError.set(null);
  }

  toggleSelected(cardId: string): void {
    const next = new Set(this.selected());
    if (next.has(cardId)) next.delete(cardId);
    else next.add(cardId);
    this.selected.set(next);
  }

  isSelected(id: string): boolean {
    return this.selected().has(id);
  }

  isRecentlyDrawn(id: string): boolean {
    return this.recentlyDrawn().has(id);
  }

  /** Move {@code dragId} to the slot occupied by {@code targetId}. */
  reorder(dragId: string, targetId: string): void {
    if (dragId === targetId) return;
    const order = [...this.order()];
    const from = order.indexOf(dragId);
    const to = order.indexOf(targetId);
    if (from < 0 || to < 0) return;
    order.splice(from, 1);
    order.splice(to, 0, dragId);
    this.order.set(order);
  }

  stageSelection(): void {
    const ids = [...this.selected()];
    if (ids.length < 3) return;
    this.staged.update((s) => [...s, ids]);
    this.selected.set(new Set());
  }

  removeStaged(index: number): void {
    this.staged.update((s) => s.filter((_, i) => i !== index));
  }

  clearStaged(): void {
    this.staged.set([]);
  }
}
