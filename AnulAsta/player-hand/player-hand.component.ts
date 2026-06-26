import { Component, input, output, signal } from '@angular/core';

/**
 * Reusable player hand — displays selectable items (cards, letters, words).
 *
 * Covers card/letter/word game subjects: razboi, ghiceste cuvantul,
 * anagrame, TOM, memory-style games, etc.
 *
 * Usage:
 *   <app-player-hand
 *     [items]="myCards"
 *     [label]="'Your Cards'"
 *     [selectable]="true"
 *     [multiSelect]="false"
 *     (itemSelect)="onCardPick($event)">
 *   </app-player-hand>
 *
 * Each item has a display value, optional disabled/used state, and a style.
 */

// -- A single item in the hand --
export interface HandItem {
  id: string | number;    // unique identifier
  display: string;        // text shown on the item: 'A', '7', 'car', 'CVC'
  disabled?: boolean;     // grayed out (already used/played)
  style?: string;         // CSS class suffix: 'default', 'selected', 'used', 'correct', 'wrong'
  tooltip?: string;       // optional hover text
}

// -- Emitted when an item is selected --
export interface HandSelectEvent {
  item: HandItem;
  index: number;
}

@Component({
  selector: 'app-player-hand',
  standalone: true,
  template: `
    <div class="hand-wrapper">
      @if (label()) { <h4 class="hand-label">{{ label() }}</h4> }

      <div class="hand-items">
        @for (item of items(); track item.id; let i = $index) {
          <button
            class="hand-item"
            [class]="'hand-item item-' + (item.style || 'default')"
            [class.selected]="isSelected(item)"
            [class.disabled]="item.disabled"
            [disabled]="!selectable() || item.disabled"
            [title]="item.tooltip || ''"
            (click)="onItemClick(item, i)">
            {{ item.display }}
          </button>
        }
      </div>

      @if (items().length === 0) {
        <p class="hand-empty">{{ emptyMsg() }}</p>
      }
    </div>
  `,
  styles: [`
    .hand-wrapper { font-family: sans-serif; }
    .hand-label { margin: 0 0 8px; }
    .hand-items { display: flex; flex-wrap: wrap; gap: 8px; }
    .hand-empty { color: #888; font-style: italic; }

    .hand-item {
      min-width: 48px; min-height: 48px;
      padding: 8px 14px;
      font-size: 1.1em; font-weight: 600;
      border: 2px solid #bdbdbd; border-radius: 8px;
      background: #fafafa; color: #333;
      cursor: pointer; user-select: none;
      transition: all .15s;
    }
    .hand-item:hover:not(:disabled) { background: #e3f2fd; border-color: #1976d2; }
    .hand-item.selected { background: #bbdefb; border-color: #1976d2; color: #0d47a1; }
    .hand-item.disabled, .hand-item:disabled {
      opacity: 0.4; cursor: not-allowed; background: #eee;
    }

    /* Style variants */
    .item-default  { background: #fafafa; }
    .item-selected { background: #bbdefb; border-color: #1976d2; }
    .item-used     { background: #e0e0e0; border-color: #9e9e9e; text-decoration: line-through; }
    .item-correct  { background: #c8e6c9; border-color: #388e3c; color: #1b5e20; }
    .item-wrong    { background: #ffcdd2; border-color: #d32f2f; color: #b71c1c; }
    .item-hidden   { background: #e0e0e0; border-color: #9e9e9e; color: transparent; }
  `]
})
export class PlayerHandComponent {
  // -- Inputs --
  readonly items = input<HandItem[]>([]);
  readonly label = input('');
  readonly selectable = input(true);
  readonly multiSelect = input(false);
  readonly emptyMsg = input('No items.');

  // -- Outputs --
  readonly itemSelect = output<HandSelectEvent>();

  // -- Internal state --
  readonly selectedIds = signal<Set<string | number>>(new Set());

  isSelected(item: HandItem): boolean {
    return this.selectedIds().has(item.id);
  }

  onItemClick(item: HandItem, index: number) {
    if (!this.selectable() || item.disabled) return;

    this.selectedIds.update(ids => {
      const next = new Set(ids);
      if (this.multiSelect()) {
        next.has(item.id) ? next.delete(item.id) : next.add(item.id);
      } else {
        next.clear();
        next.add(item.id);
      }
      return next;
    });

    this.itemSelect.emit({ item, index });
  }

  /** Clear all selections (call from parent via ViewChild) */
  clearSelection() {
    this.selectedIds.set(new Set());
  }
}
