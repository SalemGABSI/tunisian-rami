import { Injectable, signal } from '@angular/core';

/** Logical sound keys → files under /assets (drop your own audio in there). */
export type Sound =
  | 'draw'
  | 'discard'
  | 'meld'
  | 'layoff'
  | 'swap'
  | 'turn'
  | 'message'
  | 'roundEnd'
  | 'win'
  | 'error';

const SOURCES: Record<Sound, string> = {
  draw: '/assets/draw.mp3',
  discard: '/assets/discard.mp3',
  meld: '/assets/meld.mp3',
  layoff: '/assets/layoff.mp3',
  swap: '/assets/swap.mp3',
  turn: '/assets/turn.mp3',
  message: '/assets/message.mp3',
  roundEnd: '/assets/round-end.mp3',
  win: '/assets/win.mp3',
  error: '/assets/error.mp3',
};

const MUTE_KEY = 'tunisian-rami.muted';

/**
 * Plays short sound effects for game events. Each {@link play} spins up a fresh
 * Audio element so sounds can overlap; missing files / blocked autoplay fail
 * silently so gameplay is never affected. Mute state persists in localStorage.
 */
@Injectable({ providedIn: 'root' })
export class AudioService {
  private readonly muted = signal(localStorage.getItem(MUTE_KEY) === '1');
  readonly isMuted = this.muted.asReadonly();

  /** Single voice channel — a new clip cuts off whatever was playing. */
  private voice: HTMLAudioElement | null = null;

  play(sound: Sound, volume = 0.6): void {
    this.playUrl(SOURCES[sound], volume);
  }

  /** Fire-and-forget one-shot sound (sound effects may overlap). */
  playUrl(src: string, volume = 0.85): void {
    if (this.muted() || !src) return;
    try {
      const el = new Audio(src);
      el.volume = volume;
      void el.play().catch(() => {}); // ignore autoplay / missing-file errors
    } catch {
      /* no-op */
    }
  }

  /**
   * Play a voice-message clip. Only one voice can play at a time: starting a new
   * one immediately stops the previous clip.
   */
  playVoice(src: string, volume = 0.9): void {
    this.stopVoice();
    if (this.muted() || !src) return;
    try {
      const el = new Audio(src);
      el.volume = volume;
      this.voice = el;
      el.addEventListener('ended', () => {
        if (this.voice === el) this.voice = null;
      });
      void el.play().catch(() => {});
    } catch {
      /* no-op */
    }
  }

  private stopVoice(): void {
    if (this.voice) {
      try {
        this.voice.pause();
        this.voice.currentTime = 0;
      } catch {
        /* no-op */
      }
      this.voice = null;
    }
  }

  toggleMute(): void {
    const next = !this.muted();
    this.muted.set(next);
    localStorage.setItem(MUTE_KEY, next ? '1' : '0');
    if (next) this.stopVoice(); // muting silences the current voice immediately
  }
}
