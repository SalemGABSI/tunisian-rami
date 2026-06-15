import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { ApiService } from '../services/api.service';
import { GameStore } from '../services/game-store.service';
import { SessionService } from '../services/session.service';
import { StompService } from '../services/stomp.service';
import { GameView } from './game-view.component';
import { LobbyView } from './lobby-view.component';

@Component({
  selector: 'app-room',
  imports: [LobbyView, GameView],
  template: `
    @if (loading()) {
      <p>Connecting to room…</p>
    } @else if (notFound()) {
      <div class="error-banner">
        Room not found. <a routerLink="/">Back to home</a>.
      </div>
    } @else if (mismatch()) {
      <div class="error-banner">
        Your saved session is for another room.
        <button (click)="forgetAndGoHome()">Forget &amp; go home</button>
      </div>
    } @else {
      @if (store.lastError(); as err) {
        <div class="error-banner">
          <span>{{ err }}</span>
          <button (click)="store.clearError()">×</button>
        </div>
      }
      @if (store.state(); as s) {
        @switch (s.status) {
          @case ('LOBBY') { <app-lobby-view /> }
          @case ('IN_GAME') { <app-game-view /> }
          @case ('ENDED') { <app-game-view /> }
        }
      } @else {
        <p>Waiting for room state from the server…</p>
        <button (click)="resync()">Retry</button>
      }
    }
  `,
})
export class RoomComponent implements OnInit, OnDestroy {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private api = inject(ApiService);
  private session = inject(SessionService);
  private stomp = inject(StompService);
  readonly store = inject(GameStore);

  readonly loading = signal(true);
  readonly notFound = signal(false);
  readonly roomId = signal('');
  readonly mismatch = computed(() => {
    const s = this.session.current();
    return !!s && s.roomId !== this.roomId();
  });

  async ngOnInit() {
    const id = (this.route.snapshot.paramMap.get('id') ?? '').toUpperCase();
    this.roomId.set(id);
    try {
      await this.api.viewRoom(id);
    } catch {
      this.notFound.set(true);
      this.loading.set(false);
      return;
    }
    const session = this.session.current();
    if (!session || session.roomId !== id) {
      // Visitor without a seat for this room — bounce home so they can join.
      this.loading.set(false);
      return;
    }
    try {
      await this.stomp.connect(id, session.playerToken);
    } catch (err) {
      console.error('STOMP connect failed', err);
    }
    this.loading.set(false);
  }

  ngOnDestroy(): void {
    this.stomp.disconnect();
  }

  forgetAndGoHome(): void {
    this.session.clear();
    this.router.navigate(['/']);
  }

  resync(): void {
    this.stomp.resync();
  }
}
