import { Component, computed, inject, signal } from '@angular/core';
import { ApiService } from '../services/api.service';
import { GameStore } from '../services/game-store.service';
import { SessionService } from '../services/session.service';

@Component({
  selector: 'app-lobby-view',
  template: `
    @if (store.state(); as s) {
      <h2>Room <code>{{ s.roomId }}</code></h2>
      <p>Share the code above with friends, then start when everyone's seated.</p>

      <div class="player-list">
        @for (p of s.players; track p.id) {
          <div class="player-pill" [class.host]="p.id === s.hostId">
            <span>{{ p.nickname }}</span>
            @if (p.id === s.hostId) { <small>host</small> }
            @if (p.id === me()) { <small>you</small> }
          </div>
        }
      </div>

      <div class="actions">
        @if (isHost()) {
          <button class="primary"
                  (click)="start()"
                  [disabled]="!canStart() || starting()">
            Start game ({{ s.players.length }} / {{ s.players.length < 2 ? 'need 2+' : 'ready' }})
          </button>
          <button (click)="addBot()"
                  [disabled]="busy() || s.players.length >= maxPlayers()"
                  title="Adds a bot opponent for testing">
            Add bot
          </button>
        } @else {
          <em>Waiting for the host to start…</em>
        }
      </div>
    } @else {
      <p>Loading lobby…</p>
    }
  `,
  styles: [`
    h2 { margin-top: 0; color: var(--espresso); }
    code { background: var(--sand); padding: 2px 8px; border-radius: 5px; font-size: 16px; letter-spacing: 1px; }
    .player-list { display: flex; flex-wrap: wrap; gap: 8px; margin: 16px 0; }
    .player-pill {
      background: var(--panel);
      padding: 8px 14px;
      border-radius: 999px;
      box-shadow: 0 1px 3px rgba(43, 29, 18, 0.15);
      display: flex;
      align-items: center;
      gap: 6px;
    }
    .player-pill.host { background: var(--espresso); color: var(--brass); }
    .player-pill small { font-size: 11px; opacity: 0.7; }
    .actions { margin-top: 16px; }
  `],
})
export class LobbyView {
  readonly store = inject(GameStore);
  private api = inject(ApiService);
  private session = inject(SessionService);

  readonly starting = signal(false);
  readonly busy = signal(false);
  readonly me = computed(() => this.session.current()?.playerId ?? null);
  readonly isHost = computed(() => this.store.state()?.hostId === this.me());
  readonly canStart = computed(() => {
    const s = this.store.state();
    return !!s && s.players.length >= 2;
  });
  readonly maxPlayers = computed(() => 4);

  async start() {
    const s = this.store.state();
    const sess = this.session.current();
    if (!s || !sess) return;
    this.starting.set(true);
    try {
      await this.api.startGame(s.roomId, sess.playerToken);
    } catch (err) {
      this.surfaceError(err, 'failed to start');
    } finally {
      this.starting.set(false);
    }
  }

  async addBot() {
    const s = this.store.state();
    const sess = this.session.current();
    if (!s || !sess) return;
    this.busy.set(true);
    try {
      await this.api.addBot(s.roomId, sess.playerToken);
    } catch (err) {
      this.surfaceError(err, 'failed to add bot');
    } finally {
      this.busy.set(false);
    }
  }

  private surfaceError(err: unknown, fallback: string) {
    const e = err as { error?: { error?: string }; message?: string };
    this.store.lastError.set(e?.error?.error || e?.message || fallback);
  }
}
