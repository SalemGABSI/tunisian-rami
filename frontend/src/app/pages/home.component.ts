import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../services/api.service';
import { SessionService } from '../services/session.service';

@Component({
  selector: 'app-home',
  imports: [FormsModule],
  template: `
    <div class="home">
      <h1>أهلا · Welcome to the café</h1>
      <p class="tagline">Pull up a stool, pour a mint tea, and play a few hands of Tunisian Rami.</p>

      @if (lastError()) {
        <div class="error-banner">
          <span>{{ lastError() }}</span>
          <button (click)="lastError.set(null)">×</button>
        </div>
      }

      <div class="forms">
        <section class="card-panel">
          <h2>Create a new room</h2>
          <label>Your nickname
            <input type="text" [(ngModel)]="createNickname" placeholder="Alice" maxlength="24" />
          </label>
          <label>Number of rounds
            <select [(ngModel)]="rounds">
              <option [ngValue]="3">3 rounds</option>
              <option [ngValue]="5">5 rounds</option>
              <option [ngValue]="7">7 rounds</option>
            </select>
          </label>
          <label>Difficulty (opening minimum)
            <select [(ngModel)]="difficulty">
              <option value="EASY">Easy — 51 every round</option>
              <option value="MEDIUM">Medium — 51, +10 each round</option>
              <option value="HARD">Hard — 71, +10 each round</option>
            </select>
          </label>
          <button class="primary" (click)="onCreate()" [disabled]="!createNickname.trim() || busy()">
            Create room
          </button>
        </section>

        <section class="card-panel">
          <h2>Join an existing room</h2>
          <label>Your nickname
            <input type="text" [(ngModel)]="joinNickname" placeholder="Bob" maxlength="24" />
          </label>
          <label>Room code
            <input type="text" [(ngModel)]="joinRoomId" placeholder="A2C3D4" maxlength="6"
                   style="text-transform: uppercase" />
          </label>
          <button (click)="onJoin()"
                  [disabled]="!joinNickname.trim() || !joinRoomId.trim() || busy()">
            Join room
          </button>
        </section>
      </div>

      @if (existingSession(); as s) {
        <div class="info-banner">
          You have a saved seat in <strong>{{ s.roomId }}</strong> as
          <strong>{{ s.nickname }}</strong>.
          <button (click)="resume()">Resume</button>
          <button (click)="forget()" style="margin-left: 8px">Forget</button>
        </div>
      }
    </div>
  `,
  styles: [`
    .home { max-width: 760px; margin: 0 auto; }
    h1 { margin-bottom: 4px; color: var(--espresso); }
    .tagline { margin-top: 0; color: #6b4e2e; font-style: italic; }
    .forms {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 18px;
      margin-top: 24px;
    }
    @media (max-width: 720px) {
      .forms { grid-template-columns: 1fr; }
    }
    .card-panel {
      background: var(--panel);
      padding: 22px;
      border-radius: 12px;
      border-top: 5px solid var(--brass);
      box-shadow: 0 4px 14px rgba(43, 29, 18, 0.12);
      display: flex;
      flex-direction: column;
      gap: 12px;
    }
    .card-panel h2 { margin: 0 0 4px 0; font-size: 17px; color: var(--espresso); }
    label { display: flex; flex-direction: column; gap: 4px; font-size: 13px; color: #6b4e2e; font-weight: 600; }
    input, select { width: 100%; }
  `],
})
export class HomeComponent {
  private api = inject(ApiService);
  private session = inject(SessionService);
  private router = inject(Router);

  createNickname = '';
  rounds = 3;
  difficulty: 'EASY' | 'MEDIUM' | 'HARD' = 'EASY';
  joinNickname = '';
  joinRoomId = '';

  readonly lastError = signal<string | null>(null);
  readonly busy = signal(false);
  readonly existingSession = this.session.session;

  async onCreate() {
    if (this.busy()) return;
    this.busy.set(true);
    try {
      const r = await this.api.createRoom(this.createNickname.trim(), this.rounds, this.difficulty);
      this.session.save({
        roomId: r.roomId,
        playerId: r.playerId,
        playerToken: r.playerToken,
        nickname: this.createNickname.trim(),
      });
      this.router.navigate(['/room', r.roomId]);
    } catch (err) {
      this.lastError.set(this.extractError(err));
    } finally {
      this.busy.set(false);
    }
  }

  async onJoin() {
    if (this.busy()) return;
    this.busy.set(true);
    const roomId = this.joinRoomId.trim().toUpperCase();
    try {
      const r = await this.api.joinRoom(roomId, this.joinNickname.trim());
      this.session.save({
        roomId: r.roomId,
        playerId: r.playerId,
        playerToken: r.playerToken,
        nickname: this.joinNickname.trim(),
      });
      this.router.navigate(['/room', r.roomId]);
    } catch (err) {
      this.lastError.set(this.extractError(err));
    } finally {
      this.busy.set(false);
    }
  }

  resume() {
    const s = this.session.current();
    if (s) this.router.navigate(['/room', s.roomId]);
  }

  forget() {
    this.session.clear();
  }

  private extractError(err: unknown): string {
    const e = err as { error?: { error?: string }; message?: string };
    return e?.error?.error || e?.message || 'something went wrong';
  }
}
