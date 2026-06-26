import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { GameService } from '../../services/game.service';
import { GameSummary, RoundDto } from '../../models/models';
import { LeaderboardComponent, LeaderboardEntry } from '../../shared/components/leaderboard/leaderboard.component';

/**
 * ══════════════════════════════════════════════════════════════════
 * REST 1 PAGE — Player game history + detail view.
 *
 * Matches the exam's "REST 1" requirement:
 *   GET /api/stats/players/{alias}/games   → list of games
 *   GET /api/stats/games/{id}/players/{alias}/rounds  → round detail
 *
 * ── WHAT TO MODIFY ──────────────────────────────────────────────
 *   1. Table columns: adapt to your subject's data shape
 *   2. Detail view: show round-specific info (choices, scores)
 *   3. Filters: add date range, status, or other filters
 * ══════════════════════════════════════════════════════════════════
 */
@Component({
  selector: 'app-rest1-page',
  standalone: true,
  imports: [FormsModule, LeaderboardComponent],
  template: `
    <div class="rest1-container">
      <h2>Player Game History (REST 1)</h2>

      <!-- Search form -->
      <div class="search-bar">
        <input [(ngModel)]="aliasInput" placeholder="Player alias" (keyup.enter)="search()" />
        <button (click)="search()" [disabled]="!aliasInput">Search</button>
        @if (error()) { <span class="error">{{ error() }}</span> }
      </div>

      <!-- Results table -->
      @if (games().length) {
        <table class="results-table">
          <thead>
            <tr>
              <th>Game ID</th>
              <th>Winner</th>
              <th>Points</th>
              <th>Won?</th>
              <!-- ★ CUSTOMIZE: add columns for your subject -->
              <th></th>
            </tr>
          </thead>
          <tbody>
            @for (g of games(); track g.gameId) {
              <tr [class.won]="g.won" [class.selected]="selectedGameId() === g.gameId">
                <td>{{ g.gameId }}</td>
                <td>{{ g.winner }}</td>
                <td>{{ g.totalPoints }}</td>
                <td>{{ g.won ? 'Yes' : 'No' }}</td>
                <td>
                  <button class="btn-detail" (click)="showDetail(g)">
                    {{ selectedGameId() === g.gameId ? 'Hide' : 'Detail' }}
                  </button>
                </td>
              </tr>
              <!-- Inline detail row -->
              @if (selectedGameId() === g.gameId) {
                <tr class="detail-row">
                  <td colspan="5">
                    <div class="detail-content">
                      <h4>Choices</h4>
                      @if (g.choices.length) {
                        <table class="detail-table">
                          <thead>
                            <tr>
                              <th>Row</th><th>Col</th><th>Value</th><th>Result</th><th>Points</th>
                            </tr>
                          </thead>
                          <tbody>
                            @for (c of g.choices; track $index) {
                              <tr>
                                <td>{{ c.row }}</td>
                                <td>{{ c.col }}</td>
                                <td>{{ c.value ?? '—' }}</td>
                                <td>{{ c.result }}</td>
                                <td [class.positive]="c.points > 0" [class.negative]="c.points < 0">
                                  {{ c.points }}
                                </td>
                              </tr>
                            }
                          </tbody>
                        </table>
                      } @else {
                        <p class="muted">No choices recorded.</p>
                      }
                    </div>
                  </td>
                </tr>
              }
            }
          </tbody>
        </table>
      }

      @if (searched() && games().length === 0) {
        <p class="muted">No games found for "{{ lastSearched() }}".</p>
      }

      <!-- ★ CUSTOMIZE: add a leaderboard of all-time top players if needed -->
      <!--
      <app-leaderboard
        [entries]="topPlayers()"
        [columns]="['alias', 'score', 'duration']"
        [title]="'All-Time Leaderboard'">
      </app-leaderboard>
      -->
    </div>
  `,
  styles: [`
    .rest1-container { max-width: 800px; margin: 20px auto; font-family: sans-serif; }
    .search-bar { display: flex; gap: 8px; align-items: center; margin-bottom: 16px; }
    .search-bar input { padding: 8px; border: 1px solid #ccc; border-radius: 4px; flex: 1; max-width: 300px; }
    .search-bar button { padding: 8px 16px; background: #1976d2; color: white; border: none; border-radius: 4px; cursor: pointer; }
    .search-bar button:disabled { opacity: .5; cursor: not-allowed; }
    .error { color: #d32f2f; font-size: .9em; }
    .muted { color: #888; font-style: italic; }

    .results-table { width: 100%; border-collapse: collapse; }
    .results-table th, .results-table td { padding: 8px 12px; border-bottom: 1px solid #e0e0e0; text-align: left; }
    .results-table th { background: #f5f5f5; font-weight: 600; }
    tr.won { background: #e8f5e9; }
    tr.selected { background: #e3f2fd; }
    .btn-detail { padding: 4px 10px; font-size: .85em; background: #fff; border: 1px solid #ccc; border-radius: 4px; cursor: pointer; }

    .detail-row td { padding: 0; }
    .detail-content { padding: 12px 24px; background: #fafafa; border: 1px solid #e0e0e0; }
    .detail-table { width: 100%; border-collapse: collapse; margin-top: 8px; }
    .detail-table th, .detail-table td { padding: 6px 10px; border-bottom: 1px solid #eee; text-align: left; }
    .detail-table th { background: #f0f0f0; font-size: .9em; }
    .positive { color: #2e7d32; font-weight: 500; }
    .negative { color: #d32f2f; font-weight: 500; }
  `]
})
export class Rest1PageComponent {

  private readonly gameApi = inject(GameService);

  aliasInput = '';
  readonly games = signal<GameSummary[]>([]);
  readonly selectedGameId = signal<number | null>(null);
  readonly error = signal<string | null>(null);
  readonly searched = signal(false);
  readonly lastSearched = signal('');

  search(): void {
    if (!this.aliasInput.trim()) return;
    this.error.set(null);
    this.searched.set(true);
    this.lastSearched.set(this.aliasInput.trim());
    this.selectedGameId.set(null);

    this.gameApi.getPlayerGames(this.aliasInput.trim()).subscribe({
      next: games => this.games.set(games),
      error: err => {
        this.error.set(err.message);
        this.games.set([]);
      },
    });
  }

  showDetail(game: GameSummary): void {
    this.selectedGameId.update(id => id === game.gameId ? null : game.gameId);
  }
}
