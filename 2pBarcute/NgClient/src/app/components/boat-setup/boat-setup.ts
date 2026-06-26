import {Component, computed, signal} from '@angular/core';
import {CellClickEvent, GameGridComponent, GridCell} from '../game-grid/game-grid';

interface Coordinate {
  row: number;
  col: number;
}

@Component({
  selector: 'app-boat-setup',
  imports: [GameGridComponent],
  template: `
    <div class="setup-container">
      <h2>Plasează barcuța</h2>
      <p>Alege exact 2 celule vecine (orizontal sau vertical)</p>

      <app-game-grid
        [size]="4"
        [cells]="boardMatrix()"
        [clickable]="true"
        [label]="'Configurare Tablă'"
        (cellClick)="handleCellClick($event)">
      </app-game-grid>

      <div class="actions">
        <button (click)="resetSelection()" [disabled]="selectedCoordinates.length === 0">
          Resetează
        </button>
        <button (click)="submitPlacement()" [disabled]="selectedCoordinates.length !== 2">
          Confirmă și Trimite la Server
        </button>
      </div>

      @if (errorMessage) {
        <p class="error">{{ errorMessage }}</p>
      }
    </div>
  `,
  styles: [`
    .setup-container { display: flex; flex-direction: column; align-items: center; margin: 20px; }
    .actions { margin-top: 15px; }
    button { margin: 0 5px; padding: 8px 16px; cursor: pointer; }
    .error { color: red; font-weight: bold; margin-top: 10px; }
  `],
})
export class BoatSetup {
  selectedCoordinates: Coordinate[] = [];
  errorMessage: string | null = null;

  // Track state reactive triggers
  private gridTrigger = signal<number>(0);

  // Compute the 2D matrix required by app-game-grid whenever choices change
  boardMatrix = computed<GridCell[][]>(() => {
    // Read the signal to establish reactive tracking
    this.gridTrigger();

    const matrix: GridCell[][] = [];
    for (let r = 0; r < 4; r++) {
      const rowCells: GridCell[] = [];
      for (let c = 0; c < 4; c++) {
        // Check if this specific cell is one of the selected ones
        const isSelected = this.selectedCoordinates.some(coord => coord.row === r && coord.col === c);

        rowCells.push({
          display: isSelected ? '⛵' : '',
          style: isSelected ? 'ship' : 'empty' // Maps to '.cell-ship' and '.cell-empty' styling
        });
      }
      matrix.push(rowCells);
    }
    return matrix;
  });

  handleCellClick(event: CellClickEvent) {
    this.errorMessage = null;

    // 1. Check if the user is clicking an already selected cell -> Deselect it
    const existingIndex = this.selectedCoordinates.findIndex(
      c => c.row === event.row && c.col === event.col
    );
    if (existingIndex !== -1) {
      this.selectedCoordinates.splice(existingIndex, 1);
      this.gridTrigger.update(n => n + 1); // Refresh layout view
      return;
    }

    // 2. Prevent choosing more than 2 cells
    if (this.selectedCoordinates.length >= 2) {
      this.errorMessage = "Ai ales deja cele 2 poziții pentru barcuță!";
      return;
    }

    // 3. If choosing the second cell, validate adjacency
    if (this.selectedCoordinates.length === 1) {
      const firstCell = this.selectedCoordinates[0];
      if (!this.areAdjacent(firstCell, event)) {
        this.errorMessage = "Celulele trebuie să fie vecine consecutive (linie sau coloană)!";
        return;
      }
    }

    // Save coordinate and trigger grid refresh
    this.selectedCoordinates.push({ row: event.row, col: event.col });
    this.gridTrigger.update(n => n + 1);
  }

  private areAdjacent(c1: Coordinate, c2: CellClickEvent): boolean {
    const rowDiff = Math.abs(c1.row - c2.row);
    const colDiff = Math.abs(c1.col - c2.col);
    // Neighbors share an axis and differ by exactly 1 index unit
    return (rowDiff === 0 && colDiff === 1) || (rowDiff === 1 && colDiff === 0);
  }

  resetSelection() {
    this.selectedCoordinates = [];
    this.errorMessage = null;
    this.gridTrigger.update(n => n + 1);
  }

  submitPlacement() {
    if (this.selectedCoordinates.length !== 2) return;

    console.log("Sending boat data configuration payload to Backend Server:", this.selectedCoordinates);
    // Here you link up your WebSocket service or API:
    // this.mainService.submitPlayerConfig(gameId, myAlias, this.selectedCoordinates);
  }
}
