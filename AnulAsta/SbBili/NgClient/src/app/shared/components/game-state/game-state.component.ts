import { Component, input, output, computed } from '@angular/core';

/**
 * Reusable game phase display.
 *
 * Usage:
 *   <app-game-state
 *     [phase]="currentPhase()"
 *     [statusMsg]="msg()"
 *     [players]="playerList()"
 *     [scores]="scoreMap()"
 *     [winner]="winnerName()"
 *     (playAgain)="onReset()">
 *   </app-game-state>
 *
 * Phases: 'not-started' | 'waiting' | 'playing' | 'finished'
 */

export type GamePhase = 'not-started' | 'waiting' | 'playing' | 'finished';

@Component({
  selector: 'app-game-state',
  standalone: true,
  template: `
    <div class="game-state">

      <!-- NOT STARTED -->
      @if (phase() === 'not-started') {
        <div class="panel center">
          <h3>Game not started</h3>
          <p class="muted">{{ statusMsg() || 'Configure your board and join a game.' }}</p>
          <ng-content select="[slot=setup]"></ng-content>
        </div>
      }

      <!-- WAITING -->
      @if (phase() === 'waiting') {
        <div class="panel center">
          <div class="spinner"></div>
          <p class="muted">{{ statusMsg() || 'Waiting for players to join...' }}</p>
          @if (players().length) {
            <p>Players joined: <strong>{{ players().join(', ') }}</strong></p>
          }
        </div>
      }

      <!-- PLAYING -->
      @if (phase() === 'playing') {
        <div class="panel">
          @if (statusMsg()) { <p class="status-bar">{{ statusMsg() }}</p> }
          <ng-content select="[slot=playing]"></ng-content>
        </div>
      }

      <!-- FINISHED -->
      @if (phase() === 'finished') {
        <div class="panel center">
          <h3>Game Over</h3>
          @if (winner()) {
            <p class="winner">Winner: <strong>{{ winner() }}</strong></p>
          }
          @if (scores() && scores().size) {
            <div class="scoreboard">
              @for (entry of scoresArray(); track entry[0]) {
                <div class="score-row">
                  <span>{{ entry[0] }}</span>
                  <span class="points">{{ entry[1] }} pts</span>
                </div>
              }
            </div>
          }
          <button class="btn" (click)="playAgain.emit()">Play Again</button>
          <ng-content select="[slot=finished]"></ng-content>
        </div>
      }

    </div>
  `,
  styles: [`
    .game-state { font-family: sans-serif; }
    .panel { border: 1px solid #ddd; border-radius: 8px; padding: 16px; margin-bottom: 16px; }
    .center { text-align: center; }
    .muted { color: #888; font-style: italic; }
    .status-bar { padding: 8px 12px; background: #e3f2fd; border-radius: 4px; margin-bottom: 12px; }
    .winner { font-size: 1.2em; margin: 12px 0; }
    .scoreboard { margin: 12px auto; max-width: 240px; text-align: left; }
    .score-row { display: flex; justify-content: space-between; padding: 4px 0; border-bottom: 1px solid #eee; }
    .points { font-weight: bold; }
    .btn {
      padding: 8px 24px; background: #1976d2; color: white;
      border: none; border-radius: 4px; cursor: pointer; margin-top: 12px;
    }
    .btn:hover { background: #1565c0; }
    .spinner {
      width: 32px; height: 32px; margin: 0 auto 12px;
      border: 3px solid #eee; border-top-color: #1976d2;
      border-radius: 50%; animation: spin .8s linear infinite;
    }
    @keyframes spin { to { transform: rotate(360deg); } }
  `]
})
export class GameStateComponent {
  readonly phase = input<GamePhase>('not-started');
  readonly statusMsg = input('');
  readonly players = input<string[]>([]);
  readonly scores = input<Map<string, number>>(new Map());
  readonly winner = input('');
  readonly playAgain = output<void>();

  readonly scoresArray = computed<[string, number][]>(() =>
    [...this.scores().entries()].sort((a, b) => b[1] - a[1])
  );
}
