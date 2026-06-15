import { ChangeDetectionStrategy, Component, computed, inject, input, output } from '@angular/core';
import { Card } from '../types';
import { DeckService } from '../services/deck.service';

/**
 * Renders one real card face from a self-contained SVG file. Set {@code faceDown}
 * to show the deck back. {@code selectable}/{@code selected} drive the click
 * affordance; {@code caption} overlays a joker's resolved role.
 */
@Component({
  selector: 'app-card-image',
  template: `
    <div
      class="cardimg"
      [class.selectable]="selectable()"
      [class.selected]="selected()"
      [style.width.px]="width()"
      [style.height.px]="height()"
      (click)="onClick()"
    >
      <img [src]="src()" [alt]="alt()" draggable="false" />
      @if (caption()) {
        <span class="cardimg__caption">{{ caption() }}</span>
      }
    </div>
  `,
  styles: [`
    .cardimg {
      position: relative;
      display: inline-block;
      border-radius: 7px;
      background: #fff;
      box-shadow: 0 1px 3px rgba(0, 0, 0, 0.35);
      transition: transform 0.1s ease, box-shadow 0.1s ease, outline-color 0.1s ease;
      outline: 3px solid transparent;
      vertical-align: bottom;
      overflow: hidden;
    }
    .cardimg.selectable { cursor: pointer; }
    .cardimg.selectable:hover {
      transform: translateY(-6px);
      box-shadow: 0 6px 12px rgba(0, 0, 0, 0.4);
    }
    .cardimg.selected {
      outline-color: #fbbf24;
      transform: translateY(-10px);
      box-shadow: 0 8px 16px rgba(0, 0, 0, 0.45);
    }
    img { display: block; width: 100%; height: 100%; object-fit: contain; }
    .cardimg__caption {
      position: absolute;
      left: 0; right: 0; bottom: 0;
      text-align: center;
      font-size: 10px;
      font-weight: 700;
      color: #1f2937;
      background: rgba(251, 191, 36, 0.9);
      padding: 1px 0;
    }
  `],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CardImageComponent {
  private deck = inject(DeckService);

  readonly card = input.required<Card>();
  readonly faceDown = input(false);
  readonly backColor = input<'red' | 'blue'>('red');
  readonly selectable = input(false);
  readonly selected = input(false);
  readonly caption = input<string | null>(null);
  readonly width = input(64);
  readonly height = input(90);

  readonly clicked = output<Card>();

  readonly src = computed(() =>
    this.faceDown() ? this.deck.backSrc(this.backColor()) : this.deck.srcFor(this.card()),
  );

  readonly alt = computed(() => {
    const c = this.card();
    if (this.faceDown()) return 'card back';
    if (c.joker) return 'joker';
    return `${c.rank} of ${c.suit}`;
  });

  onClick(): void {
    if (this.selectable()) this.clicked.emit(this.card());
  }
}
