import { ChangeDetectionStrategy, Component, computed, effect, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NgTemplateOutlet } from '@angular/common';
import { Router } from '@angular/router';
import { CardImageComponent } from '../components/card-image.component';
import { estimateMeld, jokerRole } from '../card-display';
import Swal from 'sweetalert2';
import { AudioService } from '../services/audio.service';
import { GameStore } from '../services/game-store.service';
import { SessionService } from '../services/session.service';
import { StompService } from '../services/stomp.service';
import { Card, ChatMessage, PlayerPublicView, TableMeldView } from '../types';

interface SeatVm {
  player: PlayerPublicView;
  isCurrent: boolean;
  melds: TableMeldView[];
}

@Component({
  selector: 'app-game-view',
  imports: [CardImageComponent, NgTemplateOutlet],
  template: `
    @if (store.state(); as s) {
      <div class="layout">
      <div class="felt">
        <div class="hud">
          <span><strong>Room {{ s.roomId }}</strong> · Round {{ s.roundNumber }} / {{ s.roundsToPlay }}</span>
          <span>Stock {{ s.stockCount }} · {{ phaseLabel() }}</span>
          @if (s.ramiSecApplied) { <span class="badge">Rami sec ×2</span> }
          <button class="mute" (click)="audio.toggleMute()"
                  [title]="audio.isMuted() ? 'Unmute sounds' : 'Mute sounds'">
            {{ audio.isMuted() ? '🔇' : '🔊' }}
          </button>
        </div>

        @if (s.status === 'ENDED' && s.overallWinnerId) {
          <div class="banner win">
            🎉 Game over — winner: <strong>{{ nick(s.overallWinnerId) }}</strong>
          </div>
        } @else if (s.roundWinnerId) {
          <div class="banner">
            Round {{ s.roundNumber }} won by <strong>{{ nick(s.roundWinnerId) }}</strong>
            @if (s.ramiSecApplied) { (rami sec) }
          </div>
        }

        <!-- pinwheel table: P3 top-left, P4 right, P2 left, P1 (you) bottom, center -->
        <div class="grid">
          <div class="slot slot--p3">
            @if (seatTop(); as o) { <ng-container *ngTemplateOutlet="opp; context: { $implicit: o, horizontal: true }" /> }
          </div>

          <div class="slot slot--p4">
            @if (seatRight(); as o) { <ng-container *ngTemplateOutlet="opp; context: { $implicit: o }" /> }
          </div>

          <div class="slot slot--p2">
            @if (seatLeft(); as o) { <ng-container *ngTemplateOutlet="opp; context: { $implicit: o }" /> }
          </div>

          <!-- center: stock + discard -->
          <div class="slot slot--center">
            <div class="center-board">
              <div class="pile" (click)="drawStock()" [class.live]="canDraw()">
                <div class="pile__label">Stock</div>
                @if (s.stockCount > 0) {
                  <div class="stockstack">
                    <app-card-image class="s s2" [card]="dummy" [faceDown]="true" backColor="blue" [width]="62" [height]="86" />
                    <app-card-image class="s s1" [card]="dummy" [faceDown]="true" backColor="red" [width]="62" [height]="86" />
                  </div>
                } @else {
                  <div class="pile__empty">empty</div>
                }
                <div class="pile__count">{{ s.stockCount }}</div>
              </div>

              <div class="pile" (click)="drawDiscard()" [class.live]="canDraw() && !!s.discardTop">
                <div class="pile__label">Discard</div>
                @if (s.discardTop) {
                  <app-card-image [card]="s.discardTop" [width]="62" [height]="86" />
                } @else {
                  <div class="pile__empty">empty</div>
                }
              </div>
            </div>
          </div>

          <!-- player 1 — you (bottom) -->
          <div class="slot slot--p1">
            <div class="myhead">
              <strong>{{ myNick() }}</strong> (you) · cards {{ store.hand().length }} · pts {{ myScore() }}
              @if (iAmOpened()) { <span class="badge ok">opened</span> }
              @if (store.isMyTurn()) { <span class="badge turn">your turn</span> }
            </div>
            <div class="melds">
              @if (myMelds().length === 0) {
                <span class="muted">no melds yet</span>
              }
              @for (m of myMelds(); track m.id) {
                <ng-container *ngTemplateOutlet="meldTpl; context: { $implicit: m }" />
              }
            </div>
          </div>
        </div>

        <!-- staging panel -->
        @if (canAct()) {
          <div class="stage">
            <div class="stage__row">
              <button (click)="stage()" [disabled]="store.selected().size < 3">
                ➕ Add combination ({{ store.selected().size }} selected)
              </button>
              @for (combo of store.staged(); track $index) {
                <span class="chip">
                  {{ comboLabel(combo) }}
                  <button class="chip__x" (click)="store.removeStaged($index)">×</button>
                </span>
              }
            </div>
            @if (store.staged().length > 0) {
              <div class="stage__row">
                <span>Staged total: <strong>{{ stagedTotal() }}</strong>
                  @if (!iAmOpened()) {
                    / need {{ openingMin() }}
                    @if (stagedTotal() >= openingMin()) { <span class="badge ok">ok ✓</span> }
                    @else { <span class="badge warn">below minimum</span> }
                  }
                </span>
                <button class="primary" (click)="confirmMeld()" [disabled]="!canConfirm()">
                  ✅ Confirm meld
                </button>
                <button (click)="store.clearStaged()">Clear staging</button>
              </div>
            }
          </div>
        }

        <!-- my hand (drag to reorder) -->
        <div class="hand">
          @for (c of store.availableHand(); track c.id) {
            <span class="handcard"
                  [class.dealt]="store.isRecentlyDrawn(c.id)"
                  draggable="true"
                  (dragstart)="onDragStart(c.id, $event)"
                  (dragover)="onDragOver($event)"
                  (drop)="onDrop(c.id, $event)">
              <app-card-image
                [card]="c"
                [selectable]="canAct()"
                [selected]="store.isSelected(c.id)"
                [width]="64" [height]="90"
                (clicked)="onCardClick(c)" />
            </span>
          }
          @if (store.availableHand().length === 0) {
            <span class="muted small">no cards</span>
          }
        </div>

        <!-- actions -->
        <div class="actions">
          @if (store.isMyTurn() && s.currentCanUndoDraw) {
            <button (click)="undoDraw()" title="Return the card you took from the discard pile">
              ↩ Undo draw
            </button>
          }
          <button class="primary" (click)="discard()"
                  [disabled]="!canAct() || store.selected().size !== 1">
            🗑 Discard selected
          </button>
          <button (click)="clearSelection()"
                  [disabled]="store.selected().size === 0">Clear selection</button>
          <span class="muted small">
            @if (canDraw()) { Click the stock or discard pile to draw. }
            @else if (canAct()) { Build melds, lay off, then discard one card. }
            @else { Waiting for {{ nick(s.currentPlayerId) }}… }
          </span>
          <button (click)="leave()" style="margin-left:auto">Leave</button>
        </div>
      </div>

      <!-- messages panel (its own rectangle, right of the table) -->
      <aside class="msg-panel">
        <div class="msg-panel__title">☕ Café messages</div>
        <p class="msg-panel__hint">Tap to send to everyone</p>
        <div class="msg-panel__list">
          @for (m of quickMessages; track m.file) {
            <button class="msgbtn" (click)="sendQuick(m)">🔊 {{ m.label }}</button>
          }
        </div>
      </aside>
      </div>

      <!-- ===== templates ===== -->
      <ng-template #opp let-o let-horizontal="horizontal">
        <div class="oppbox" [class.turn]="o.isCurrent">
          <div class="oppbox__name">
            {{ o.player.nickname }}
            @if (o.isCurrent) { <span class="dot"></span> }
          </div>
          <div class="oppbox__meta">cards {{ o.player.handSize }} · pts {{ o.player.score }}
            @if (o.player.opened) { · opened }
          </div>
          <div class="oppbox__cards">
            @for (i of fan(o.player.handSize); track i) {
              <app-card-image [card]="dummy" [faceDown]="true"
                [backColor]="i % 2 === 0 ? 'red' : 'blue'"
                [width]="30" [height]="42" />
            }
          </div>
          @if (o.melds.length) {
            <div class="oppbox__melds" [class.horiz]="horizontal">
              @for (m of o.melds; track m.id) {
                <ng-container *ngTemplateOutlet="meldTpl; context: { $implicit: m, compact: true }" />
              }
            </div>
          }
        </div>
      </ng-template>

      <ng-template #meldTpl let-m let-compact="compact">
        <div class="meld" [class.compact]="compact">
          <div class="meld__cards meld__cards--zoomable"
               (click)="openZoom(m)" title="Click to enlarge">
            @for (c of m.cards; track c.id; let i = $index) {
              <app-card-image
                [card]="c"
                [width]="compact ? 40 : 46"
                [height]="compact ? 56 : 64"
                [caption]="c.joker ? roleOf(m, i) : null" />
            }
          </div>
          @if (canAct()) {
            <div class="meld__actions">
              <button (click)="layoff(m.id)" [disabled]="store.selected().size === 0">Lay off</button>
              @if (jokerIndex(m) >= 0) {
                <button (click)="jokerSwap(m.id)" [disabled]="store.selected().size !== 1">Swap joker</button>
              }
            </div>
          }
        </div>
      </ng-template>
      <!-- meld zoom overlay -->
      @if (zoomMeld(); as zm) {
        <div class="overlay" (click)="closeZoom()">
          <div class="meldzoom" (click)="$event.stopPropagation()">
            <div class="meldzoom__head">
              <strong>{{ nick(zm.ownerId) }}</strong>
              · {{ zm.type === 'SEQUENCE' ? 'Run' : 'Set' }} · {{ zm.meldValue }} pts
            </div>
            <div class="meldzoom__cards">
              @for (c of zm.cards; track c.id; let i = $index) {
                <app-card-image [card]="c" [width]="108" [height]="151"
                  [caption]="c.joker ? roleOf(zm, i) : null" />
              }
            </div>
            <button class="primary" (click)="closeZoom()">Close</button>
          </div>
        </div>
      }

      <!-- round-end / game-over standings overlay -->
      @if (showResults()) {
        <div class="overlay">
          <div class="results">
            <h2>{{ s.gameOver ? '🏆 Game Over' : 'Round ' + s.roundNumber + ' of ' + s.roundsToPlay + ' complete' }}</h2>
            @if (s.roundWinnerId && !s.gameOver) {
              <p class="results__sub">
                <strong>{{ nick(s.roundWinnerId) }}</strong> went out
                @if (s.ramiSecApplied) { <span class="tag">rami sec ×2</span> }
              </p>
            }
            @if (s.gameOver && s.overallWinnerId) {
              <p class="results__sub">Winner: <strong>{{ nick(s.overallWinnerId) }}</strong> (lowest total)</p>
            }
            <table class="standings">
              <thead><tr><th>#</th><th>Player</th><th>Total</th></tr></thead>
              <tbody>
                @for (row of standings(); track row.id) {
                  <tr [class.me]="row.id === meId()" [class.lead]="row.rank === 1">
                    <td>{{ row.rank }}</td>
                    <td>{{ row.nickname }}@if (row.id === meId()) { <span class="you">you</span> }</td>
                    <td>{{ row.score }}</td>
                  </tr>
                }
              </tbody>
            </table>
            <div class="results__foot">
              @if (s.gameOver) {
                <span>Returning to lobby in {{ countdown() }}s…</span>
                <button class="primary" (click)="exitToLobby()">Leave now</button>
              } @else {
                <span>Next round in {{ countdown() }}s…</span>
              }
            </div>
          </div>
        </div>
      }
    } @else {
      <p>Loading game…</p>
    }
  `,
  styles: [`
    .layout { display: flex; gap: 14px; align-items: stretch; }
    .felt { flex: 1 1 auto; min-width: 0; min-height: 72vh; }
    .msg-panel {
      width: 220px; flex-shrink: 0;
      background: var(--panel, #fffaf0); color: var(--ink, #2b1d12);
      border-radius: 14px; padding: 14px;
      border-top: 5px solid var(--brass, #c8a04a);
      box-shadow: 0 4px 14px rgba(43, 29, 18, 0.18);
      display: flex; flex-direction: column; gap: 4px;
      align-self: flex-start;
      position: sticky; top: 16px;
    }
    .msg-panel__title { font-family: Georgia, serif; font-weight: 700; font-size: 16px; color: var(--espresso, #2b1d12); }
    .msg-panel__hint { margin: 0 0 8px; font-size: 12px; color: #6b4e2e; font-style: italic; }
    .msg-panel__list { display: flex; flex-direction: column; gap: 8px; }
    .msg-panel__list .msgbtn { width: 100%; text-align: left; }
    @media (max-width: 820px) {
      .layout { flex-direction: column; }
      .msg-panel { width: auto; position: static; }
      .msg-panel__list { flex-direction: row; flex-wrap: wrap; }
      .msg-panel__list .msgbtn { width: auto; }
    }
    .felt {
      background:
        radial-gradient(circle at 50% 32%, var(--felt-1) 0%, var(--felt-2) 72%, #0d3a1f 100%);
      border-radius: 16px;
      padding: 18px;
      color: #f0fdf4;
      display: flex;
      flex-direction: column;
      gap: 12px;
      /* dark-wood café-table frame with a thin brass inner line */
      border: 12px solid;
      border-image: linear-gradient(145deg, var(--wood-1), var(--wood-2)) 1;
      box-shadow:
        inset 0 0 0 2px rgba(200, 160, 74, 0.5),
        inset 0 0 70px rgba(0, 0, 0, 0.45),
        0 10px 30px rgba(43, 29, 18, 0.4);
    }
    .hud {
      display: flex; gap: 16px; align-items: center;
      font-size: 13px; opacity: 0.95;
    }
    .hud .mute {
      margin-left: auto; padding: 2px 8px; font-size: 14px;
      background: rgba(255,250,240,0.15); color: #f0fdf4;
      border: 1px solid rgba(200,160,74,0.5);
    }
    .badge {
      background: rgba(255,255,255,0.18); padding: 1px 8px; border-radius: 999px;
      font-size: 11px; font-weight: 700;
    }
    .badge.ok { background: #bbf7d0; color: #14532d; }
    .badge.warn { background: #fecaca; color: #7f1d1d; }
    .badge.turn { background: #fbbf24; color: #422006; }
    .banner {
      background: rgba(255,255,255,0.92); color: #14532d;
      padding: 8px 14px; border-radius: 8px; font-size: 14px;
    }
    .banner.win { background: #fde68a; color: #422006; font-weight: 700; }
    /* pinwheel: P3 spans top-left, P4 right, P2 left, P1 (you) bottom-right, center middle */
    .grid {
      display: grid;
      grid-template-columns: minmax(220px, 1fr) minmax(200px, 0.9fr) minmax(220px, 1fr);
      grid-template-rows: minmax(120px, auto) minmax(150px, auto) minmax(120px, auto);
      grid-template-areas:
        "p3 p3     p4"
        "p2 center p4"
        "p2 p1     p1";
      gap: 10px;
    }
    .slot { display: flex; flex-direction: column; }
    .slot--p1 { grid-area: p1; }
    .slot--p2 { grid-area: p2; }
    .slot--p3 { grid-area: p3; }
    .slot--p4 { grid-area: p4; }
    /* each player zone is a soft panel on the felt */
    .slot--p1, .slot--p2, .slot--p3, .slot--p4 {
      background: rgba(0, 0, 0, 0.18);
      border: 1px solid rgba(200, 160, 74, 0.25);
      border-radius: 12px;
      padding: 10px;
      gap: 6px;
    }
    .slot--center {
      grid-area: center; justify-self: stretch; align-self: stretch;
      display: flex; flex-direction: column; gap: 12px; justify-content: center;
      background: rgba(0, 0, 0, 0.22);
      border: 1px solid rgba(200, 160, 74, 0.35);
      border-radius: 14px;
      padding: 12px;
    }
    .myhead { font-size: 13px; display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
    .center-board {
      display: flex; gap: 18px; align-items: flex-start; justify-content: center;
    }
    .pile {
      display: flex; flex-direction: column; align-items: center; gap: 4px;
      padding: 8px; border-radius: 10px; transition: background 0.12s;
    }
    .pile.live { cursor: pointer; background: rgba(251,191,36,0.18); outline: 2px solid #fbbf24; }
    .pile.live:hover { background: rgba(251,191,36,0.32); }
    .pile__label { font-size: 11px; opacity: 0.85; }
    .pile__count { font-size: 11px; opacity: 0.85; }
    .pile__empty {
      width: 62px; height: 86px; border: 1px dashed rgba(255,255,255,0.4);
      border-radius: 8px; display: grid; place-items: center; font-size: 11px; opacity: 0.6;
    }
    .stockstack { position: relative; width: 68px; height: 92px; }
    .stockstack .s { position: absolute; top: 0; left: 0; }
    .stockstack .s2 { transform: translate(5px, 5px); }
    .stockstack .s1 { transform: translate(0, 0); }

    /* quick pre-written message buttons (used in the right-hand panel) */
    .msgbtn {
      font-size: 14px; padding: 6px 12px; border-radius: 10px;
      background: #fffdf7; border: 1px solid var(--brass, #c8a04a);
      color: #2b1d12;
    }
    .msgbtn:hover { background: #f6ecd5; }

    .oppbox {
      flex: 1; border-radius: 10px;
      display: flex; flex-direction: column; gap: 4px;
    }
    .oppbox.turn { outline: 2px solid #fbbf24; }
    .oppbox__name { font-weight: 700; font-size: 13px; display: flex; align-items: center; gap: 6px; }
    .oppbox__meta { font-size: 11px; opacity: 0.85; }
    .oppbox__cards { display: flex; flex-wrap: wrap; gap: 0; justify-content: center; }
    .oppbox__cards app-card-image { margin-left: -16px; }
    .oppbox__cards app-card-image:first-child { margin-left: 0; }
    .oppbox__melds { display: flex; flex-direction: column; gap: 6px; margin-top: 4px; }
    /* top (and bottom) players lay their melds out horizontally */
    .oppbox__melds.horiz { flex-direction: row; flex-wrap: wrap; }
    .dot { width: 8px; height: 8px; border-radius: 50%; background: #fbbf24; display: inline-block; }
    .melds { display: flex; flex-wrap: wrap; gap: 10px; justify-content: center; }
    .meld {
      background: rgba(255,255,255,0.12); border-radius: 8px; padding: 6px;
      display: flex; flex-direction: column; gap: 4px;
    }
    .meld.compact { background: rgba(255,255,255,0.12); padding: 4px; border-radius: 8px; }
    .meld__cards { display: flex; }
    .meld__cards--zoomable { cursor: zoom-in; }
    .meld__cards app-card-image { margin-left: -10px; }
    .meld__cards app-card-image:first-child { margin-left: 0; }
    /* opponents' melds: minimal overlap so every card stays readable */
    .meld.compact .meld__cards { gap: 1px; flex-wrap: wrap; }
    .meld.compact .meld__cards app-card-image { margin-left: 0; }
    .meld__actions { display: flex; gap: 6px; }
    .meld__actions button { font-size: 11px; padding: 3px 8px; }
    .stage {
      background: rgba(251,191,36,0.14); border: 1px solid rgba(251,191,36,0.5);
      border-radius: 10px; padding: 10px; display: flex; flex-direction: column; gap: 8px;
    }
    .stage__row { display: flex; gap: 10px; align-items: center; flex-wrap: wrap; }
    .chip {
      background: rgba(255,255,255,0.9); color: #14532d; border-radius: 999px;
      padding: 3px 6px 3px 12px; font-size: 12px; font-weight: 600;
      display: inline-flex; align-items: center; gap: 4px;
    }
    .chip__x { border: none; background: #14532d; color: #fff; border-radius: 50%;
      width: 18px; height: 18px; padding: 0; line-height: 1; font-size: 12px; }
    .hand {
      background: rgba(0,0,0,0.25); border-radius: 10px; padding: 12px;
      display: flex; flex-wrap: wrap; gap: 2px; min-height: 96px;
      align-items: flex-end; justify-content: center;
    }
    .handcard { display: inline-block; }
    .handcard.dealt { animation: dealIn 0.45s cubic-bezier(0.2, 0.8, 0.3, 1); }
    @keyframes dealIn {
      0%   { transform: translateY(-130px) scale(0.55); opacity: 0; }
      70%  { opacity: 1; }
      100% { transform: translateY(0) scale(1); opacity: 1; }
    }
    .actions {
      display: flex; gap: 10px; align-items: center; flex-wrap: wrap;
    }
    .muted { opacity: 0.8; }
    .small { font-size: 12px; }

    .meldzoom {
      background: var(--panel, #fffaf0); color: var(--ink, #2b1d12);
      border-radius: 14px; padding: 20px 24px;
      border-top: 6px solid var(--brass, #c8a04a);
      box-shadow: 0 20px 50px rgba(0,0,0,0.5);
      text-align: center; max-width: 92vw;
    }
    .meldzoom__head { font-size: 16px; margin-bottom: 14px; color: #6b4e2e; }
    .meldzoom__cards {
      display: flex; gap: 8px; flex-wrap: wrap; justify-content: center;
      margin-bottom: 16px;
    }
    .overlay {
      position: fixed; inset: 0; z-index: 50;
      background: rgba(20, 12, 6, 0.62);
      display: grid; place-items: center;
      animation: fadeIn 0.2s ease;
    }
    @keyframes fadeIn { from { opacity: 0; } to { opacity: 1; } }
    .results {
      background: var(--panel, #fffaf0);
      color: var(--ink, #2b1d12);
      border-radius: 14px;
      padding: 24px 28px;
      min-width: 340px; max-width: 90vw;
      box-shadow: 0 20px 50px rgba(0,0,0,0.5);
      border-top: 6px solid var(--brass, #c8a04a);
      text-align: center;
    }
    .results h2 { margin: 0 0 6px; font-size: 22px; }
    .results__sub { margin: 0 0 14px; color: #6b4e2e; }
    .results__sub .tag {
      background: var(--crimson, #9b2226); color: #fff;
      padding: 1px 8px; border-radius: 999px; font-size: 11px; margin-left: 6px;
    }
    .standings { width: 100%; border-collapse: collapse; margin-bottom: 14px; }
    .standings th, .standings td {
      padding: 7px 10px; text-align: left; border-bottom: 1px solid #ecdcc0;
      font-size: 14px;
    }
    .standings th { color: #8a6d3b; font-weight: 600; }
    .standings td:last-child, .standings th:last-child { text-align: right; }
    .standings tr.lead td { font-weight: 700; }
    .standings tr.me { background: #fbf1d9; }
    .standings .you {
      font-size: 10px; background: var(--brass, #c8a04a); color: #2b1d12;
      border-radius: 999px; padding: 1px 6px; margin-left: 6px;
    }
    .results__foot {
      display: flex; align-items: center; justify-content: center; gap: 12px;
      color: #6b4e2e; font-size: 14px;
    }
  `],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class GameView {
  readonly store = inject(GameStore);
  private stomp = inject(StompService);
  private session = inject(SessionService);
  private router = inject(Router);
  readonly audio = inject(AudioService);

  /** Placeholder card for face-down renders (back image ignores rank/suit). */
  readonly dummy: Card = { id: '_', rank: null, suit: null, joker: false };

  /** Meld currently shown enlarged (click any meld to zoom), or null. */
  readonly zoomMeld = signal<TableMeldView | null>(null);
  openZoom(m: TableMeldView): void { this.zoomMeld.set(m); }
  closeZoom(): void { this.zoomMeld.set(null); }

  /**
   * Pre-written voice messages (clips live in /assets). Tapping one broadcasts
   * it, and every player hears the clip and sees the popup.
   */
  readonly quickMessages = [
    { label: 'يرحم والدين والديك', file: '9-yar7am-waldin-waldik.mp3' },
    { label: 'إجا دوق البنّة', file: 'ija-mena-w-dou9-el-benna.mp3' },
    { label: 'هيا اطرح تحرّك', file: 'haya-trah-t7arak.mp3' },
    { label: 'باش نرجع للشراب', file: 'bech-narja3-lechrab.mp3' },
    { label: 'ما ترواّح كان فرحان', file: 'matrawa7-ken-far7an.mp3' },
    { label: 'وه وه على', file: 'wouh-wouh-3la.mp3' },
    { label: 'فتحي', file: 'fat7i.mp3' },
    { label: 'راني منيك', file: 'rani-mnyk-rani-mnyk.mp3' },
  ];

  readonly meId = computed(() => this.session.current()?.playerId ?? null);

  readonly myMelds = computed(() => this.meldsFor(this.meId()));

  // ---- round-end / game-over standings overlay --------------------------
  readonly countdown = signal(8);
  private timer: ReturnType<typeof setInterval> | undefined;
  private overlayActive = false;

  readonly showResults = computed(() => {
    const s = this.store.state();
    return !!s && (s.gameOver || !!s.roundWinnerId);
  });

  /** Players ranked by total score ascending (lowest total leads). */
  readonly standings = computed(() => {
    const s = this.store.state();
    if (!s) return [];
    return [...s.players]
      .sort((a, b) => a.score - b.score)
      .map((p, i) => ({ ...p, rank: i + 1 }));
  });

  private wasMyTurn = false;
  private lastErrorSeen: string | null = null;

  constructor() {
    // Show a popup toast for every broadcast quick message (all players).
    this.store.chat$.pipe(takeUntilDestroyed()).subscribe((m) => this.pushToast(m));

    // Manage the 8-second countdown whenever the results overlay shows/hides,
    // and chime once when it opens.
    effect(() => {
      const show = this.showResults();
      if (show && !this.overlayActive) {
        this.overlayActive = true;
        this.audio.play(this.store.state()?.gameOver ? 'win' : 'roundEnd');
        this.startCountdown();
      } else if (!show && this.overlayActive) {
        this.overlayActive = false;
        this.stopCountdown();
      }
    });

    // Ding when it becomes my turn (draw phase).
    effect(() => {
      const mine = this.store.isMyTurn() && this.store.state()?.phase === 'AWAITING_DRAW';
      if (mine && !this.wasMyTurn) this.audio.play('turn');
      this.wasMyTurn = mine;
    });

    // Play an error blip whenever a new rejection arrives.
    effect(() => {
      const err = this.store.lastError();
      if (err && err !== this.lastErrorSeen && !err.startsWith('disconnected')) {
        this.audio.play('error');
      }
      this.lastErrorSeen = err;
    });
  }

  private startCountdown(): void {
    this.countdown.set(8);
    this.stopCountdown();
    this.timer = setInterval(() => {
      const next = this.countdown() - 1;
      this.countdown.set(next < 0 ? 0 : next);
      if (next <= 0) {
        this.stopCountdown();
        if (this.store.state()?.gameOver) this.exitToLobby();
      }
    }, 1000);
  }

  private stopCountdown(): void {
    if (this.timer) {
      clearInterval(this.timer);
      this.timer = undefined;
    }
  }

  exitToLobby(): void {
    this.stopCountdown();
    this.stomp.disconnect();
    this.session.clear();
    this.router.navigate(['/']);
  }

  /** Opponents in seating order starting just after me. */
  private readonly opponents = computed<PlayerPublicView[]>(() => {
    const s = this.store.state();
    const me = this.meId();
    if (!s || !me) return [];
    const idx = s.players.findIndex((p) => p.id === me);
    if (idx < 0) return s.players.filter((p) => p.id !== me);
    const out: PlayerPublicView[] = [];
    for (let k = 1; k < s.players.length; k++) {
      out.push(s.players[(idx + k) % s.players.length]);
    }
    return out;
  });

  // Memoized per-seat view-models so the template doesn't recompute on every CD.
  readonly seatTop = computed(() => this.seat('top'));
  readonly seatLeft = computed(() => this.seat('left'));
  readonly seatRight = computed(() => this.seat('right'));

  private seat(pos: 'top' | 'left' | 'right'): SeatVm | null {
    const opp = this.opponents();
    const s = this.store.state();
    if (!s) return null;
    // Slot assignment by opponent count.
    let map: Record<string, number | undefined>;
    if (opp.length <= 1) map = { top: 0, left: undefined, right: undefined };
    else if (opp.length === 2) map = { left: 0, right: 1, top: undefined };
    else map = { left: 0, top: 1, right: 2 };
    const i = map[pos];
    if (i === undefined || !opp[i]) return null;
    const p = opp[i];
    return { player: p, isCurrent: s.currentPlayerId === p.id, melds: this.meldsFor(p.id) };
  }

  meldsFor(playerId: string | null): TableMeldView[] {
    const s = this.store.state();
    if (!s || !playerId) return [];
    return s.melds.filter((m) => m.ownerId === playerId);
  }

  fan(n: number): number[] {
    return Array.from({ length: Math.min(n, 14) }, (_, i) => i);
  }

  nick(id: string | null): string {
    return this.store.state()?.players.find((p) => p.id === id)?.nickname ?? '';
  }

  myNick(): string { return this.nick(this.meId()); }
  myScore(): number {
    return this.store.state()?.players.find((p) => p.id === this.meId())?.score ?? 0;
  }
  iAmOpened(): boolean {
    return !!this.store.state()?.players.find((p) => p.id === this.meId())?.opened;
  }
  openingMin(): number {
    return this.store.state()?.openingMinimum ?? 51;
  }

  phaseLabel(): string {
    const p = this.store.state()?.phase;
    if (p === 'AWAITING_DRAW') return 'awaiting draw';
    if (p === 'AWAITING_DISCARD') return 'awaiting discard';
    return '';
  }

  canDraw(): boolean {
    return this.store.isMyTurn() && this.store.state()?.phase === 'AWAITING_DRAW';
  }
  canAct(): boolean {
    return this.store.isMyTurn() && this.store.state()?.phase === 'AWAITING_DISCARD';
  }

  roleOf(m: TableMeldView, i: number): string | null {
    return jokerRole(m.type, m.positions, m.suit, m.rank, i);
  }

  jokerIndex(m: TableMeldView): number {
    return m.cards.findIndex((c) => c.joker);
  }

  comboLabel(ids: string[]): string {
    const cards = this.store.hand().filter((c) => ids.includes(c.id));
    const est = estimateMeld(cards);
    return `${ids.length} cards · ${est.value} pts`;
  }

  stagedTotal(): number {
    let total = 0;
    for (const ids of this.store.staged()) {
      const cards = this.store.hand().filter((c) => ids.includes(c.id));
      total += estimateMeld(cards).value;
    }
    return total;
  }

  canConfirm(): boolean {
    if (this.store.staged().length === 0) return false;
    if (this.iAmOpened()) return true;
    return this.stagedTotal() >= this.openingMin();
  }

  // ---- actions ----------------------------------------------------------

  onCardClick(c: Card): void {
    this.store.toggleSelected(c.id);
  }

  clearSelection(): void {
    this.store.selected.set(new Set());
  }

  // ---- drag to reorder hand --------------------------------------------
  private draggedId: string | null = null;

  onDragStart(id: string, ev: DragEvent): void {
    this.draggedId = id;
    ev.dataTransfer?.setData('text/plain', id);
    if (ev.dataTransfer) ev.dataTransfer.effectAllowed = 'move';
  }

  onDragOver(ev: DragEvent): void {
    ev.preventDefault();
    if (ev.dataTransfer) ev.dataTransfer.dropEffect = 'move';
  }

  onDrop(targetId: string, ev: DragEvent): void {
    ev.preventDefault();
    const dragged = this.draggedId ?? ev.dataTransfer?.getData('text/plain') ?? null;
    if (dragged) this.store.reorder(dragged, targetId);
    this.draggedId = null;
  }

  drawStock(): void { if (this.canDraw()) { this.audio.play('draw'); this.stomp.draw('STOCK'); } }
  drawDiscard(): void { if (this.canDraw()) { this.audio.play('draw'); this.stomp.draw('DISCARD'); } }
  undoDraw(): void { this.stomp.undoDraw(); }

  /** Broadcast a pre-written voice message; it plays + pops up for every player. */
  sendQuick(msg: { label: string; file: string }): void {
    this.stomp.sendMessage(msg.label, msg.file);
  }

  private pushToast(m: ChatMessage): void {
    if (m.sound) this.audio.playVoice(`/assets/${m.sound}`);
    else this.audio.play('message');
    Swal.fire({
      toast: true,
      position: 'top-end',
      timer: 4000,
      timerProgressBar: true,
      showConfirmButton: false,
      title: `💬 ${m.nickname}`,
      text: m.text,
      background: '#fffaf0',
      color: '#2b1d12',
      iconColor: '#b5532a',
    });
  }

  stage(): void { this.store.stageSelection(); }

  confirmMeld(): void {
    const combos = this.store.staged();
    if (combos.length === 0) return;
    this.audio.play('meld');
    this.stomp.meld(combos);
    this.store.markPlayed(combos.flat()); // hide melded cards instantly
    this.store.clearStaged();
  }

  layoff(meldId: string): void {
    const ids = [...this.store.selected()];
    if (ids.length === 0) return;
    this.audio.play('layoff');
    this.stomp.layoff(meldId, ids);
    this.store.markPlayed(ids);
    this.clearSelection();
  }

  jokerSwap(meldId: string): void {
    const s = this.store.state();
    const meld = s?.melds.find((m) => m.id === meldId);
    if (!meld) return;
    const ji = this.jokerIndex(meld);
    const ids = [...this.store.selected()];
    if (ji < 0 || ids.length !== 1) return;
    this.audio.play('swap');
    this.stomp.jokerSwap(meldId, ji, ids[0]);
  }

  discard(): void {
    const ids = [...this.store.selected()];
    if (ids.length !== 1) return;
    this.audio.play('discard');
    this.stomp.discard(ids[0]);
    this.store.markPlayed(ids);   // remove from hand instantly; restored if rejected
    this.clearSelection();
  }

  leave(): void {
    this.stomp.leave();
    this.stomp.disconnect();
    this.session.clear();
    this.router.navigate(['/']);
  }
}
