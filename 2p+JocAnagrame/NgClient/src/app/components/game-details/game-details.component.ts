import {Component, inject, Input, OnInit, signal} from '@angular/core';
import {ApiService} from '../../services/api.service';

/**
 * Reusable component — displays all past games with participants, rounds, scores, winners.
 *
 * Usage as routed page:
 *   <app-game-details />
 *
 * Usage embedded inside another component:
 *   <app-game-details [embedded]="true" />
 *
 * Data source: GET /api/game/details
 */

export interface RoundDetail {
  roundNumber: number;
  targetWord: string;
  playerGuesses: Record<string, string>;
  roundScores: Record<string, number>;
}

export interface ParticipantDetail {
  username: string;
  totalScore: number;
  lettersReceived: string[];
}

export interface GameDetail {
  gameId: number;
  status: string;
  winner: string;
  participants: ParticipantDetail[];
  rounds: RoundDetail[];
}

@Component({
  selector: 'app-game-details',
  standalone: true,
  template: `
    <div class="details-wrapper" [class.embedded]="embedded">

      @if (!embedded) {
        <h2>Istoric Jocuri</h2>
      }

      @if (loading()) {
        <p class="muted">Se incarca...</p>
      }

      @if (error()) {
        <p style="color: red;">{{ error() }}</p>
      }

      @if (!loading() && games().length === 0) {
        <p class="muted">Nu exista jocuri inregistrate.</p>
      }

      @for (game of games(); track game.gameId) {
        <div class="game-card">
          <div class="game-header">
            <strong>Joc #{{ game.gameId }}</strong>
            <span class="badge" [class.playing]="game.status === 'PLAYING'"
                                [class.finished]="game.status === 'FINISHED'"
                                [class.not-started]="game.status === 'NOT_STARTED'">
              {{ game.status }}
            </span>
          </div>

          @if (game.winner) {
            <p class="winner-line">Castigator: <strong>{{ game.winner }}</strong></p>
          }

          <!-- Participanti -->
          @if (game.participants.length > 0) {
            <div class="section">
              <h4>Participanti</h4>
              <table class="details-table">
                <thead>
                  <tr>
                    <th>Jucator</th>
                    <th>Scor Total</th>
                  </tr>
                </thead>
                <tbody>
                  @for (p of game.participants; track p.username) {
                    <tr>
                      <td>{{ p.username }}</td>
                      <td class="score-cell">{{ p.totalScore }} pts</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }

          <!-- Runde -->
          @if (game.rounds.length > 0) {
            <div class="section">
              <h4>Runde</h4>
              @for (round of game.rounds; track round.roundNumber) {
                <div class="round-card">
                  <p class="round-header">
                    Runda {{ round.roundNumber }} — Cuvant tinta:
                    <strong class="target-word">{{ round.targetWord }}</strong>
                  </p>
                  <table class="details-table">
                    <thead>
                      <tr>
                        <th>Jucator</th>
                        <th>Cuvant Ghicit</th>
                        <th>Puncte Runda</th>
                      </tr>
                    </thead>
                    <tbody>
                      @for (entry of objectEntries(round.playerGuesses); track entry[0]) {
                        <tr>
                          <td>{{ entry[0] }}</td>
                          <td class="guess-cell">{{ entry[1] }}</td>
                          <td class="score-cell">{{ round.roundScores[entry[0]] }} pts</td>
                        </tr>
                      }
                    </tbody>
                  </table>
                </div>
              }
            </div>
          }
        </div>
      }

      @if (!embedded) {
        <button class="refresh-btn" (click)="loadGames()">Reincarca</button>
      }
    </div>
  `,
  styles: [`
    .details-wrapper { font-family: sans-serif; max-width: 700px; }
    .details-wrapper:not(.embedded) { margin: 20px auto; padding: 0 16px; }
    .game-card { border: 1px solid #ddd; border-radius: 8px; padding: 16px; margin-bottom: 16px; }
    .game-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; font-size: 1.1em; }
    .badge { padding: 2px 10px; border-radius: 12px; font-size: 0.8em; color: white; }
    .badge.playing { background: #1976d2; }
    .badge.finished { background: #2e7d32; }
    .badge.not-started { background: #999; }
    .winner-line { color: #2e7d32; margin: 4px 0 12px; }
    .section { margin-top: 12px; }
    .section h4 { margin: 0 0 6px; color: #555; }
    .round-card { background: #fafafa; border: 1px solid #eee; border-radius: 6px; padding: 10px; margin-bottom: 8px; }
    .round-header { margin: 0 0 8px; }
    .target-word { color: #2e7d32; font-size: 1.1em; }
    .details-table { width: 100%; border-collapse: collapse; font-size: 0.95em; }
    .details-table th, .details-table td { padding: 6px 10px; text-align: left; border-bottom: 1px solid #eee; }
    .details-table th { color: #777; font-weight: 600; }
    .score-cell { font-weight: bold; color: #1565c0; }
    .guess-cell { font-family: monospace; letter-spacing: 2px; }
    .muted { color: #888; font-style: italic; }
    .refresh-btn { margin-top: 12px; padding: 8px 20px; background: #1976d2; color: white; border: none; border-radius: 4px; cursor: pointer; }
    .refresh-btn:hover { background: #1565c0; }
  `]
})
export class GameDetailsComponent implements OnInit {

  @Input() embedded = false;

  private api = inject(ApiService);

  games = signal<GameDetail[]>([]);
  loading = signal(false);
  error = signal<string | null>(null);

  ngOnInit() {
    this.loadGames();
  }

  loadGames() {
    this.loading.set(true);
    this.error.set(null);
    this.api.get<GameDetail[]>('/game/details').subscribe({
      next: (data) => {
        this.games.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err.message || 'Eroare la incarcarea datelor');
        this.loading.set(false);
      }
    });
  }

  /** Helper for iterating over Record<string, string> in the template */
  objectEntries(obj: Record<string, string>): [string, string][] {
    return Object.entries(obj);
  }
}
