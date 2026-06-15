import { Injectable, signal } from '@angular/core';

/**
 * Persistent client identity used for STOMP reconnection. Stored in
 * localStorage so a browser refresh resumes the same seat.
 */

interface Session {
  roomId: string;
  playerId: string;
  playerToken: string;
  nickname: string;
}

const KEY = 'tunisian-rami.session';

@Injectable({ providedIn: 'root' })
export class SessionService {
  readonly session = signal<Session | null>(this.load());

  save(s: Session): void {
    localStorage.setItem(KEY, JSON.stringify(s));
    this.session.set(s);
  }

  clear(): void {
    localStorage.removeItem(KEY);
    this.session.set(null);
  }

  current(): Session | null {
    return this.session();
  }

  isFor(roomId: string): boolean {
    return this.session()?.roomId === roomId;
  }

  private load(): Session | null {
    const raw = localStorage.getItem(KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw) as Session;
    } catch {
      return null;
    }
  }
}
