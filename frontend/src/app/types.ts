// Mirrors the backend JSON contract. Keep field names identical to what
// the Java records produce so JSON deserialization is direct.

export type Suit = 'CLUBS' | 'DIAMONDS' | 'HEARTS' | 'SPADES';
export type RankName =
  | 'ACE' | 'TWO' | 'THREE' | 'FOUR' | 'FIVE' | 'SIX' | 'SEVEN'
  | 'EIGHT' | 'NINE' | 'TEN' | 'JACK' | 'QUEEN' | 'KING';

export type RoomStatus = 'LOBBY' | 'IN_GAME' | 'ENDED';
export type TurnPhase = 'AWAITING_DRAW' | 'AWAITING_DISCARD';
export type DrawSource = 'STOCK' | 'DISCARD';

export interface Card {
  id: string;
  rank: RankName | null;
  suit: Suit | null;
  joker: boolean;
}

export interface PlayerPublicView {
  id: string;
  nickname: string;
  handSize: number;
  opened: boolean;
  score: number;
  roundsWon: number;
}

export interface PlayerLobbyView {
  id: string;
  nickname: string;
  handSize: number;
  opened: boolean;
  score: number;
}

export interface TableMeldView {
  id: string;
  ownerId: string;
  type: 'SEQUENCE' | 'SET';
  cards: Card[];
  positions: number[] | null;
  suit: Suit | null;
  rank: RankName | null;
  meldValue: number;
}

export interface RuleSet {
  minPlayers: number;
  maxPlayers: number;
  handSize: number;
  openingMinimum: number;
  allowLayoffOnOpponents: boolean;
  maxJokersPerCombination: number;
  setsRequireDistinctSuits: boolean;
  allowJokerSwap: boolean;
  ramiSecBonus: boolean;
  aceScoreValue: number;
  jokerScoreValue: number;
  gameTargetTotal: number;
  mustPlayTakenDiscard: boolean;
  forbidDiscardingPlayable: boolean;
}

export interface RoomView {
  id: string;
  status: RoomStatus;
  hostId: string;
  players: PlayerLobbyView[];
  ruleSet: RuleSet;
  maxPlayers: number;
}

export interface CreateRoomResponse {
  roomId: string;
  playerId: string;
  playerToken: string;
}

export interface JoinRoomResponse {
  roomId: string;
  playerId: string;
  playerToken: string;
}

export interface GameStateView {
  roomId: string;
  status: RoomStatus;
  roundNumber: number;
  roundsToPlay: number;
  openingMinimum: number;
  currentPlayerId: string | null;
  phase: TurnPhase | null;
  discardTop: Card | null;
  stockCount: number;
  melds: TableMeldView[];
  players: PlayerPublicView[];
  roundWinnerId: string | null;
  ramiSecApplied: boolean;
  gameOver: boolean;
  overallWinnerId: string | null;
  currentCanUndoDraw: boolean;
  hostId: string;
}

export interface PrivateHandView {
  roomId: string;
  playerId: string;
  hand: Card[];
}

export interface ErrorMessage {
  error: string;
}

export interface ChatMessage {
  playerId: string;
  nickname: string;
  text: string;
  sound?: string | null;
}
