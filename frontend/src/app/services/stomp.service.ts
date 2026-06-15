import { Injectable } from '@angular/core';
import { Client, IMessage, StompSubscription } from '@stomp/stompjs';
import { Subject } from 'rxjs';
import {
  ChatMessage,
  DrawSource,
  ErrorMessage,
  GameStateView,
  PrivateHandView,
} from '../types';

/**
 * Single shared STOMP connection per browser tab. Talks directly to the Spring
 * backend on :8080 (native WebSocket — no SockJS layer, no dev-server proxy).
 * Re-connecting with the same token resumes the same seat via the auth
 * interceptor on the server.
 */
@Injectable({ providedIn: 'root' })
export class StompService {
  private client: Client | null = null;
  private subs: StompSubscription[] = [];
  private currentRoomId: string | null = null;

  readonly state$ = new Subject<GameStateView>();
  readonly hand$ = new Subject<PrivateHandView>();
  readonly error$ = new Subject<ErrorMessage>();
  readonly messages$ = new Subject<ChatMessage>();
  readonly connected$ = new Subject<boolean>();

  connect(roomId: string, token: string): Promise<void> {
    if (this.client) this.disconnect();
    this.currentRoomId = roomId;

    return new Promise<void>((resolve, reject) => {
      const proto = window.location.protocol === 'https:' ? 'wss' : 'ws';
      // In the Angular dev server (:4200) the backend runs separately on :8080;
      // when served by Spring Boot (production / tunnel / cloud) it shares the
      // same origin, so use the current host:port as-is.
      const devServer = window.location.port === '4200';
      const wsHost = devServer ? `${window.location.hostname}:8080` : window.location.host;
      // Token and roomId travel as query params so the server's handshake
      // handler can authenticate the WS upgrade itself and attach the Principal
      // to the session. The STOMP CONNECT frame doesn't need them.
      const brokerURL = `${proto}://${wsHost}/ws`
        + `?token=${encodeURIComponent(token)}&roomId=${encodeURIComponent(roomId)}`;

      const client = new Client({
        brokerURL,
        reconnectDelay: 2000,
        debug: () => {},
        onConnect: () => {
          this.subs.push(
            client.subscribe(`/topic/room/${roomId}/state`, (m: IMessage) =>
              this.state$.next(JSON.parse(m.body)),
            ),
            client.subscribe('/user/queue/state', (m: IMessage) =>
              this.state$.next(JSON.parse(m.body)),
            ),
            client.subscribe('/user/queue/hand', (m: IMessage) =>
              this.hand$.next(JSON.parse(m.body)),
            ),
            client.subscribe('/user/queue/error', (m: IMessage) =>
              this.error$.next(JSON.parse(m.body)),
            ),
            client.subscribe(`/topic/room/${roomId}/messages`, (m: IMessage) =>
              this.messages$.next(JSON.parse(m.body)),
            ),
          );
          this.connected$.next(true);
          this.resync();
          resolve();
        },
        onStompError: (frame) => {
          console.error('[STOMP] error frame', frame.headers, frame.body);
          this.connected$.next(false);
          reject(new Error(frame.headers['message'] || 'STOMP error'));
        },
        onWebSocketError: (ev) => console.error('[STOMP] websocket error', ev),
        onWebSocketClose: (ev) => {
          console.warn('[STOMP] websocket closed', ev);
          this.connected$.next(false);
        },
      });
      this.client = client;
      client.activate();
    });
  }

  disconnect(): void {
    this.subs.forEach((s) => s.unsubscribe());
    this.subs = [];
    if (this.client) {
      void this.client.deactivate();
      this.client = null;
    }
    this.currentRoomId = null;
  }

  isConnected(): boolean {
    return !!this.client && this.client.connected;
  }

  draw(source: DrawSource): void {
    this.publish('draw', { source });
  }

  meld(combinations: string[][]): void {
    this.publish('meld', { combinations });
  }

  layoff(meldId: string, cardIds: string[]): void {
    this.publish('layoff', { meldId, cardIds });
  }

  jokerSwap(meldId: string, jokerIndex: number, cardId: string): void {
    this.publish('jokerSwap', { meldId, jokerIndex, cardId });
  }

  discard(cardId: string): void {
    this.publish('discard', { cardId });
  }

  undoDraw(): void {
    this.publish('undoDraw', {});
  }

  sendMessage(text: string, sound?: string): void {
    this.publish('message', { text, sound: sound ?? null });
  }

  resync(): void {
    this.publish('resync', {});
  }

  leave(): void {
    this.publish('leave', {});
  }

  private publish(action: string, body: object): void {
    if (!this.client || !this.client.connected || !this.currentRoomId) return;
    this.client.publish({
      destination: `/app/room/${this.currentRoomId}/${action}`,
      body: JSON.stringify(body),
    });
  }
}
