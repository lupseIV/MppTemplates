import { Component, Input, Output, EventEmitter } from '@angular/core';

/**
 * Reusable game grid — supports both square (size×size) and rectangular (rows×cols) layouts.
 *
 * Square grid usage:
 *   <app-game-grid [size]="3" [cells]="myBoard" [clickable]="true"
 *     [label]="'My Board'" (cellClick)="onCellClick($event)">
 *   </app-game-grid>
 *
 * Rectangular / linear track usage:
 *   <app-game-grid [rows]="1" [cols]="6" [cells]="trackCells"
 *     [clickable]="false" [label]="'Board Track'">
 *   </app-game-grid>
 *
 * Priority: if [rows]/[cols] are set they win; otherwise [size] gives a square grid.
 *
 * Cell interface — adapt per game:
 *   { display: string; style: string }
 *
 * display = text/emoji shown in cell
 * style   = CSS class name applied to cell ('default' | 'hit' | 'miss' | 'ship' | 'selected' | etc.)
 */

export interface GridCell {
  display: string;   // text/emoji to show
  style: string;     // CSS class: 'default', 'hit', 'miss', 'ship', 'selected', 'highlight'
}

export interface CellClickEvent {
  row: number;
  col: number;
}

@Component({
  selector: 'app-game-grid',
  standalone: true,
  template: `
    <div class="grid-wrapper">
      @if (label) { <h4 class="grid-label">{{ label }}</h4> }
      <div class="grid" [style.grid-template-columns]="'repeat(' + effectiveCols + ', ' + cellSize + 'px)'">
        @for (row of rowIndices; track row) {
          @for (col of colIndices; track col) {
            <div class="cell"
                 [class]="getCellClass(row, col)"
                 [class.clickable]="clickable"
                 [style.width.px]="cellSize"
                 [style.height.px]="cellSize"
                 (click)="onCellClick(row, col)">
              {{ getCellDisplay(row, col) }}
            </div>
          }
        }
      </div>
    </div>
  `,
  styles: [`
    .grid-wrapper { display: inline-block; }
    .grid-label { margin: 0 0 8px; text-align: center; }
    .grid { display: grid; gap: 3px; }
    .cell {
      border: 1px solid #999; border-radius: 2px;
      display: flex; align-items: center; justify-content: center;
      font-size: 18px; user-select: none; transition: background .15s;
    }
    .clickable { cursor: pointer; }
    .clickable:hover { filter: brightness(0.92); }

    /* Cell style classes — extend as needed */
    .cell-default    { background: #f5f5f5; }
    .cell-hit        { background: #ffcdd2; }
    .cell-miss       { background: #e0e0e0; }
    .cell-ship       { background: #bbdefb; }
    .cell-selected   { background: #c8e6c9; }
    .cell-highlight  { background: #fff9c4; }
    .cell-empty      { background: #fafafa; }
  `]
})
export class GameGridComponent {
  /** Square grid shorthand (size × size). Ignored when rows/cols are set. */
  @Input() size = 3;
  /** Explicit row count — takes priority over size */
  @Input() rows = 0;
  /** Explicit column count — takes priority over size */
  @Input() cols = 0;
  /** Cell size in pixels */
  @Input() cellSize = 52;
  /** 2D array [row][col] of GridCell */
  @Input() cells: GridCell[][] = [];
  /** Whether cells are clickable */
  @Input() clickable = false;
  /** Optional label above the grid */
  @Input() label = '';

  @Output() cellClick = new EventEmitter<CellClickEvent>();

  get effectiveRows(): number { return this.rows > 0 ? this.rows : this.size; }
  get effectiveCols(): number { return this.cols > 0 ? this.cols : this.size; }

  get rowIndices(): number[] {
    return Array.from({ length: this.effectiveRows }, (_, i) => i);
  }

  get colIndices(): number[] {
    return Array.from({ length: this.effectiveCols }, (_, i) => i);
  }

  getCellDisplay(row: number, col: number): string {
    return this.cells?.[row]?.[col]?.display ?? '';
  }

  getCellClass(row: number, col: number): string {
    const style = this.cells?.[row]?.[col]?.style ?? 'default';
    return 'cell cell-' + style;
  }

  onCellClick(row: number, col: number) {
    if (this.clickable) {
      this.cellClick.emit({ row, col });
    }
  }
}
