import { Card, RankName, Suit } from './types';

const RANK_SHORT: Record<RankName, string> = {
  ACE: 'A', TWO: '2', THREE: '3', FOUR: '4', FIVE: '5',
  SIX: '6', SEVEN: '7', EIGHT: '8', NINE: '9', TEN: '10',
  JACK: 'J', QUEEN: 'Q', KING: 'K',
};

const SUIT_SYMBOL: Record<Suit, string> = {
  CLUBS: '♣',
  DIAMONDS: '♦',
  HEARTS: '♥',
  SPADES: '♠',
};

const RANK_ORDER: Record<RankName, number> = {
  ACE: 1, TWO: 2, THREE: 3, FOUR: 4, FIVE: 5, SIX: 6, SEVEN: 7,
  EIGHT: 8, NINE: 9, TEN: 10, JACK: 11, QUEEN: 12, KING: 13,
};

export function rankShort(rank: RankName | null): string {
  return rank ? RANK_SHORT[rank] : '?';
}

export function suitSymbol(suit: Suit | null): string {
  return suit ? SUIT_SYMBOL[suit] : '?';
}

export function cardLabel(card: Card): string {
  if (card.joker) return 'Joker';
  return `${rankShort(card.rank)}${suitSymbol(card.suit)}`;
}

/** Stable sort key so hand layout doesn't jitter as new cards arrive. */
export function sortHand(hand: Card[]): Card[] {
  const suitOrder: Record<Suit, number> = {
    CLUBS: 0, DIAMONDS: 1, HEARTS: 2, SPADES: 3,
  };
  return [...hand].sort((a, b) => {
    if (a.joker && !b.joker) return 1;
    if (!a.joker && b.joker) return -1;
    if (a.joker && b.joker) return a.id.localeCompare(b.id);
    const s = suitOrder[a.suit!] - suitOrder[b.suit!];
    if (s !== 0) return s;
    return RANK_ORDER[a.rank!] - RANK_ORDER[b.rank!];
  });
}

// --- client-side meld value estimate (server stays authoritative) ----------

function rankValue(rank: RankName): number {
  if (rank === 'ACE') return 10;
  if (rank === 'JACK' || rank === 'QUEEN' || rank === 'KING') return 10;
  return RANK_ORDER[rank];
}

function positionValue(p: number): number {
  if (p === 1) return 1;        // ace low
  if (p === 14) return 10;      // ace high
  if (p >= 11 && p <= 13) return 10;
  return p;                     // 2..10
}

export interface MeldEstimate {
  type: 'SET' | 'SEQUENCE' | 'INVALID';
  value: number;
}

/**
 * Best-effort meld value, mirroring the server's scoring for display in the
 * staging panel. The backend re-validates and is the source of truth.
 */
export function estimateMeld(cards: Card[]): MeldEstimate {
  if (cards.length < 3) return { type: 'INVALID', value: 0 };
  const naturals = cards.filter((c) => !c.joker);
  const jokers = cards.length - naturals.length;
  if (naturals.length < jokers || naturals.length === 0) {
    return { type: 'INVALID', value: 0 };
  }

  // Set: all naturals share a rank (max 4 cards).
  const sameRank = naturals.every((c) => c.rank === naturals[0].rank);
  if (sameRank && cards.length <= 4) {
    return { type: 'SET', value: cards.length * rankValue(naturals[0].rank!) };
  }

  // Sequence: all naturals share a suit and form a contiguous run.
  const suit = naturals[0].suit;
  if (!naturals.every((c) => c.suit === suit)) return { type: 'INVALID', value: 0 };

  const n = cards.length;
  // Try ace-low and ace-high interpretations; keep the first that fits.
  const aceHighChoices = naturals.some((c) => c.rank === 'ACE') ? [false, true] : [false];
  for (const aceHigh of aceHighChoices) {
    const positions = naturals.map((c) =>
      c.rank === 'ACE' ? (aceHigh ? 14 : 1) : RANK_ORDER[c.rank!],
    );
    const distinct = new Set(positions);
    if (distinct.size !== positions.length) continue;
    const minP = Math.min(...positions);
    const maxP = Math.max(...positions);
    if (maxP - minP + 1 > n) continue;
    // Lowest legal start that still contains all naturals (matches engine).
    const start = Math.max(1, maxP - n + 1);
    const end = start + n - 1;
    if (end > 14) continue;
    let value = 0;
    for (let p = start; p <= end; p++) value += positionValue(p);
    return { type: 'SEQUENCE', value };
  }
  return { type: 'INVALID', value: 0 };
}

/** A joker's resolved role inside a played table meld, e.g. "=6♣" or "=K". */
export function jokerRole(
  type: 'SEQUENCE' | 'SET',
  positions: number[] | null,
  suit: Suit | null,
  rank: RankName | null,
  index: number,
): string | null {
  if (type === 'SEQUENCE' && positions && suit) {
    const p = positions[index];
    const r =
      p === 1 || p === 14 ? 'A'
      : p === 11 ? 'J'
      : p === 12 ? 'Q'
      : p === 13 ? 'K'
      : String(p);
    return `=${r}${suitSymbol(suit)}`;
  }
  if (type === 'SET' && rank) return `=${rankShort(rank)}`;
  return null;
}
