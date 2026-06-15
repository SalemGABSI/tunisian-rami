import { Injectable } from '@angular/core';
import { Card, RankName, Suit } from '../types';

/**
 * Maps a {@link Card} to the URL of its bundled, self-contained SVG file
 * under {@code /cards}. Each card is an independent file (richardschneider/cardsJS,
 * LGPL) plus a locally-drawn JOKER and the deck back, so rendering is a plain
 * {@code <img>} with no cross-references.
 */
@Injectable({ providedIn: 'root' })
export class DeckService {
  srcFor(card: Card): string {
    if (card.joker) return '/cards/JOKER.svg';
    return `/cards/${this.rankCode(card.rank!)}${this.suitCode(card.suit!)}.svg`;
  }

  /**
   * The 108-card game is two physical decks: one red-backed, one blue-backed.
   * Face-down cards alternate colour so the table reads as two decks.
   */
  backSrc(color: 'red' | 'blue' = 'red'): string {
    return color === 'blue' ? '/cards/BACK_BLUE.svg' : '/cards/BACK_RED.svg';
  }

  private suitCode(suit: Suit): string {
    switch (suit) {
      case 'CLUBS': return 'C';
      case 'DIAMONDS': return 'D';
      case 'HEARTS': return 'H';
      case 'SPADES': return 'S';
    }
  }

  private rankCode(rank: RankName): string {
    switch (rank) {
      case 'ACE': return 'A';
      case 'TWO': return '2';
      case 'THREE': return '3';
      case 'FOUR': return '4';
      case 'FIVE': return '5';
      case 'SIX': return '6';
      case 'SEVEN': return '7';
      case 'EIGHT': return '8';
      case 'NINE': return '9';
      case 'TEN': return '10';
      case 'JACK': return 'J';
      case 'QUEEN': return 'Q';
      case 'KING': return 'K';
    }
  }
}
