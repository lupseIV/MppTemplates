import { Component, Input, Output, EventEmitter } from '@angular/core';
import { CommonModule } from '@angular/common';

/**
 * Reusable round tracker — shows current round progress.
 *
 * Covers multi-round game subjects: TOM (3 rounds), ghiceste cuvantul,
 * cauta obiecte (3 rounds), anagrame, etc.
 *
 * Usage:
 *   <app-round-tracker
 *     [currentRound]="round"
 *     [totalRounds]="3"
 *     [roundResults]="results"
 *     [showResults]="true">
 *   </app-round-tracker>
 */

// -- Result for a single round --
export interface RoundResult {
  round: number;
  description: string;   // e.g. "You guessed position (2,3) — 5 pts"
  points: number;
}

@Component({
  selector: 'app-round-tracker',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="rt-wrapper">
      <!-- Round progress bar -->
      <div class="rt-header">
        <span class="rt-label">Round {{ currentRound }} / {{ totalRounds }}</span>
        <div class="rt-bar">
          @for (r of roundNumbers; track r) {
            <div class="rt-dot"
                 [class.completed]="r < currentRound"
                 [class.current]="r === currentRound"
                 [class.pending]="r > currentRound">
              {{ r }}
            </div>
          }
        </div>
      </div>

      <!-- Optional: round results history -->
      @if (showResults && roundResults.length > 0) {
        <div class="rt-results">
          @for (res of roundResults; track res.round) {
            <div class="rt-result-row">
              <span class="rt-round-num">R{{ res.round }}</span>
              <span class="rt-desc">{{ res.description }}</span>
              <span class="rt-pts" [class.positive]="res.points > 0"
                    [class.negative]="res.points < 0">
                {{ res.points > 0 ? '+' : '' }}{{ res.points }} pts
              </span>
            </div>
          }
          <div class="rt-total">
            Total: <strong>{{ totalPoints }} pts</strong>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .rt-wrapper { font-family: sans-serif; margin-bottom: 12px; }
    .rt-header { display: flex; align-items: center; gap: 12px; margin-bottom: 8px; }
    .rt-label { font-weight: 600; white-space: nowrap; }

    .rt-bar { display: flex; gap: 6px; }
    .rt-dot {
      width: 32px; height: 32px; border-radius: 50%;
      display: flex; align-items: center; justify-content: center;
      font-size: 0.85em; font-weight: 600;
      border: 2px solid #bdbdbd; background: #fafafa; color: #999;
    }
    .rt-dot.completed { background: #c8e6c9; border-color: #388e3c; color: #2e7d32; }
    .rt-dot.current   { background: #bbdefb; border-color: #1976d2; color: #0d47a1; }
    .rt-dot.pending    { background: #fafafa; border-color: #e0e0e0; color: #bbb; }

    .rt-results {
      margin-top: 8px; padding: 8px 12px;
      background: #fafafa; border-radius: 6px; border: 1px solid #e0e0e0;
    }
    .rt-result-row {
      display: flex; align-items: center; gap: 8px;
      padding: 4px 0; border-bottom: 1px solid #eee;
    }
    .rt-round-num { font-weight: 600; color: #888; min-width: 30px; }
    .rt-desc { flex: 1; }
    .rt-pts { font-weight: 600; min-width: 60px; text-align: right; }
    .rt-pts.positive { color: #2e7d32; }
    .rt-pts.negative { color: #d32f2f; }
    .rt-total { text-align: right; padding-top: 6px; margin-top: 4px; }
  `]
})
export class RoundTrackerComponent {
  // -- Inputs --
  @Input() currentRound = 1;
  @Input() totalRounds = 3;
  @Input() roundResults: RoundResult[] = [];
  @Input() showResults = true;

  /** Array [1, 2, ..., totalRounds] for the dot display */
  get roundNumbers(): number[] {
    return Array.from({ length: this.totalRounds }, (_, i) => i + 1);
  }

  /** Sum of all round results */
  get totalPoints(): number {
    return this.roundResults.reduce((sum, r) => sum + r.points, 0);
  }
}
