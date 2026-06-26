import { Component, Input } from '@angular/core';
import { CommonModule } from '@angular/common';

/**
 * Reusable leaderboard / clasament display.
 *
 * Covers all game subjects that show a ranking at the end.
 * Displays a sorted list of players with configurable columns.
 *
 * Usage:
 *   <app-leaderboard
 *     [entries]="leaderboardData"
 *     [columns]="['alias', 'score', 'duration']"
 *     [title]="'Clasament'"
 *     [sortBy]="'score'"
 *     [sortDir]="'desc'">
 *   </app-leaderboard>
 *
 * Adapt columns to your subject: some show duration, rounds, attempts, etc.
 */

// -- Each row in the leaderboard --
export interface LeaderboardEntry {
  alias: string;
  score: number;
  duration?: number;    // game duration in seconds (optional)
  attempts?: number;    // number of attempts/rounds (optional)
  date?: string;        // date/time the game started (optional)
  [key: string]: any;   // allow extra fields per subject
}

@Component({
  selector: 'app-leaderboard',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="lb-wrapper">
      @if (title) { <h4 class="lb-title">{{ title }}</h4> }

      @if (sortedEntries.length === 0) {
        <p class="lb-empty">No entries yet.</p>
      } @else {
        <table class="lb-table">
          <thead>
            <tr>
              <th>#</th>
              @for (col of columns; track col) {
                <th>{{ formatHeader(col) }}</th>
              }
            </tr>
          </thead>
          <tbody>
            @for (entry of sortedEntries; track entry.alias; let i = $index) {
              <tr [class.highlight]="highlightAlias === entry.alias"
                  [class.top-3]="i < 3">
                <td class="rank">{{ i + 1 }}</td>
                @for (col of columns; track col) {
                  <td>{{ formatValue(entry, col) }}</td>
                }
              </tr>
            }
          </tbody>
        </table>
      }
    </div>
  `,
  styles: [`
    .lb-wrapper { font-family: sans-serif; }
    .lb-title { margin: 0 0 8px; }
    .lb-empty { color: #888; font-style: italic; }
    .lb-table { width: 100%; border-collapse: collapse; }
    .lb-table th, .lb-table td {
      padding: 6px 12px; border-bottom: 1px solid #e0e0e0; text-align: left;
    }
    .lb-table th { background: #f5f5f5; font-weight: 600; font-size: 0.9em; }
    .rank { font-weight: bold; color: #888; width: 40px; }
    tr.top-3 .rank { color: #f57f17; }
    tr.highlight { background: #e3f2fd; font-weight: 500; }
  `]
})
export class LeaderboardComponent {
  // -- Inputs --
  @Input() entries: LeaderboardEntry[] = [];
  @Input() columns: string[] = ['alias', 'score'];  // which fields to show as columns
  @Input() title = 'Leaderboard';
  @Input() sortBy = 'score';           // field to sort by
  @Input() sortDir: 'asc' | 'desc' = 'desc';  // desc = highest first
  @Input() highlightAlias = '';        // highlight current player's row

  /** Sort entries by the configured field */
  get sortedEntries(): LeaderboardEntry[] {
    return [...this.entries].sort((a, b) => {
      const valA = a[this.sortBy] ?? 0;
      const valB = b[this.sortBy] ?? 0;
      return this.sortDir === 'desc' ? valB - valA : valA - valB;
    });
  }

  /** Convert field name to display header: 'totalScore' → 'Total Score' */
  formatHeader(col: string): string {
    return col.replace(/([A-Z])/g, ' $1').replace(/^./, s => s.toUpperCase());
  }

  /** Format cell value — handles duration (seconds → mm:ss) */
  formatValue(entry: LeaderboardEntry, col: string): string {
    const val = entry[col];
    if (val === null || val === undefined) return '—';
    // Format duration as mm:ss if column is 'duration'
    if (col === 'duration' && typeof val === 'number') {
      const m = Math.floor(val / 60);
      const s = val % 60;
      return `${m}:${s.toString().padStart(2, '0')}`;
    }
    return String(val);
  }
}
