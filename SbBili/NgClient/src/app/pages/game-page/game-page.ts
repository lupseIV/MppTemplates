import { Component, effect, inject, signal, computed } from '@angular/core';
import { ApiService } from '../../services/api.service';
import { GameService } from '../../services/game.service';
import { WebSocketService } from '../../services/websocket.service';
import {
  Event, EventType, MoveResult, GameOver,
  Game, GameStatus, ConfigItem, ConfigValue, GameSetup
} from '../../models/models';

import { GameStateComponent, GamePhase } from '../../shared/components/game-state/game-state.component';

@Component({
  selector: 'app-game-page',
  standalone: true,
  imports: [GameStateComponent],
  template: `
    <app-game-state
      [phase]="phase()"
      [statusMsg]="statusMsg()"
      [players]="playerNames()"
      [scores]="scoreMap()"
      [winner]="winnerName()"
      (playAgain)="onCreate()">

      <!-- ═══ SETUP (not-started phase) ═══════════════════════════ -->
      <div slot="setup">
        <button (click)="onCreate()">Creeaza Joc</button>
        @if (waitingGames().length) {
          <h4>Jocuri in asteptare</h4>
          @for (g of waitingGames(); track g.gameId) {
            <button (click)="onJoin(g.gameId)">
              Intra in Jocul #{{ g.gameId }} ({{ g.playersJoined }} jucatori)
            </button>
          }
        }
        <button (click)="loadWaiting()">Refresh</button>
      </div>

      <!-- ═══ PLAYING PHASE ═══════════════════════════════════════ -->
      <div slot="playing">

        <!-- ── CONFIG SELECTION (Cerinta 2) ─────────────────────── -->
        @if (game()?.status === 'CONFIGURING' && configurations().length > 0) {
          <div class="config-selection">
            <h3>Alege o configuratie ({{ chooserAlias() }}):</h3>
            @if (isChooser()) {
              @for (config of configurations(); track $index) {
                <div class="config-option" (click)="onSelectConfig($index)">
                  <strong>Configuratia {{ $index + 1 }}:</strong>
                  {{ configDisplay(config) }}
                </div>
              }
            } @else {
              <p class="muted">Asteptam ca {{ chooserAlias() }} sa aleaga configuratia...</p>
              @for (config of configurations(); track $index) {
                <div class="config-option readonly">
                  <strong>Configuratia {{ $index + 1 }}:</strong>
                  {{ configDisplay(config) }}
                </div>
              }
            }
          </div>
        }

        <!-- ── GAMEPLAY (Cerinta 3) ────────────────────────────── -->
        @if (game()?.status === 'IN_PROGRESS') {
          <div class="game-info">
            <p><strong>Runda:</strong> {{ currentRound() }} / {{ totalRounds() }}</p>
            <p><strong>Configuratie:</strong> {{ trackDisplay() }}</p>
          </div>

          <!-- Player positions -->
          <div class="track">
            <div class="track-cell start" [class.occupied]="playersAtPos(-1).length > 0">
              <div class="cell-label">START</div>
              @for (p of playersAtPos(-1); track p) {
                <span class="player-marker">{{ p }}</span>
              }
            </div>
            @for (val of trackValues(); track $index) {
              <div class="track-cell" [class.occupied]="playersAtPos($index).length > 0">
                <div class="cell-value">{{ val }}</div>
                <div class="cell-index">pos {{ $index }}</div>
                @for (p of playersAtPos($index); track p) {
                  <span class="player-marker">{{ p }}</span>
                }
              </div>
            }
          </div>

          <!-- Scores -->
          <div class="scores">
            @for (p of playerNames(); track p) {
              <div class="score-item" [class.active]="game()?.currentTurn === p">
                <strong>{{ p }}:</strong> {{ playerScores()[p] ?? 0 }} pts
                (poz: {{ playerPositions()[p] ?? 'start' }})
              </div>
            }
          </div>

          <!-- Generate number button -->
          @if (isMyTurn()) {
            <button class="btn-generate" (click)="onGenerateNumber()">
              Genereaza Numar
            </button>
          } @else {
            <p class="muted">Randul lui {{ game()?.currentTurn }}...</p>
          }

          <!-- Last move feedback -->
          @if (lastMoveMsg()) {
            <div class="move-feedback" [class.positive]="lastMovePositive()" [class.negative]="!lastMovePositive()">
              <p><strong>{{ lastMove()?.alias }}</strong> a generat <strong>{{ lastMove()?.diceValue }}</strong></p>
              <p>{{ lastMoveMsg() }}</p>
            </div>
          }

          <!-- Move history this round -->
          @if (moveHistory().length) {
            <div class="history">
              <h4>Mutari in aceasta runda:</h4>
              @for (m of moveHistory(); track $index) {
                <div class="history-item">
                  <strong>{{ m.alias }}</strong>: Y={{ m.diceValue }},
                  poz={{ m.row }}, {{ m.points > 0 ? '+' : '' }}{{ m.points }} pts
                  ({{ m.message }})
                </div>
              }
            </div>
          }
        }
      </div>

      <!-- ═══ FINISHED PHASE (Cerinta 4) ═════════════════════════ -->
      <div slot="finished">
        @if (gameOverData()) {
          <div class="game-over-details">
            <h3>Rezultate finale</h3>

            <div class="winner-box">
              <p>Castigator(i): <strong>{{ gameOverData()!.winners.join(', ') }}</strong></p>
              <p>Punctaj total: <strong>{{ gameOverData()!.totalPoints }}</strong></p>
            </div>

            <h4>Punctaje:</h4>
            @for (entry of scoreEntries(); track entry[0]) {
              <div class="score-row">
                <span>{{ entry[0] }}</span>
                <span>{{ entry[1] }} pts</span>
              </div>
            }

            <h4>Runde castigate:</h4>
            @for (entry of roundsWonEntries(); track entry[0]) {
              <div class="score-row">
                <span>{{ entry[0] }}</span>
                <span>
                  @if (entry[1].length > 0) {
                    Rundele: {{ entry[1].join(', ') }}
                  } @else {
                    -
                  }
                </span>
              </div>
            }
          </div>
        }
      </div>
    </app-game-state>
  `,
  styles: [`
    button { padding: 8px 16px; margin: 4px; border: 1px solid #ccc; border-radius: 4px; cursor: pointer; background: #fff; }
    button:hover { background: #e3f2fd; }
    .muted { color: #888; font-style: italic; }

    .config-selection { margin: 16px 0; }
    .config-option {
      border: 2px solid #ccc; border-radius: 8px; padding: 12px;
      margin: 8px 0; cursor: pointer; transition: all 0.2s;
    }
    .config-option:hover:not(.readonly) { border-color: #1976d2; background: #e3f2fd; }
    .config-option.readonly { cursor: default; opacity: 0.7; }

    .game-info { margin: 12px 0; padding: 10px; background: #f5f5f5; border-radius: 6px; }
    .game-info p { margin: 4px 0; }

    .track {
      display: flex; gap: 4px; flex-wrap: wrap; margin: 16px 0; padding: 8px;
      background: #fafafa; border-radius: 8px; border: 1px solid #e0e0e0;
    }
    .track-cell {
      min-width: 70px; padding: 8px; border: 1px solid #ddd; border-radius: 4px;
      text-align: center; background: white;
    }
    .track-cell.start { background: #e8f5e9; border-color: #4caf50; }
    .track-cell.occupied { background: #fff3e0; border-color: #ff9800; }
    .cell-value { font-weight: bold; font-size: 1.1em; }
    .cell-index { font-size: 0.75em; color: #999; }
    .cell-label { font-size: 0.8em; font-weight: bold; color: #4caf50; }
    .player-marker {
      display: inline-block; margin: 2px; padding: 2px 6px;
      background: #1976d2; color: white; border-radius: 10px; font-size: 0.75em;
    }

    .scores { display: flex; gap: 16px; flex-wrap: wrap; margin: 12px 0; }
    .score-item { padding: 8px 12px; border: 1px solid #ddd; border-radius: 4px; }
    .score-item.active { border-color: #1976d2; background: #e3f2fd; font-weight: bold; }

    .btn-generate {
      padding: 12px 32px; font-size: 1.1em; background: #4caf50; color: white;
      border: none; border-radius: 6px; cursor: pointer; margin: 16px 0;
    }
    .btn-generate:hover { background: #388e3c; }

    .move-feedback {
      padding: 10px 14px; border-radius: 6px; margin: 12px 0;
    }
    .move-feedback p { margin: 2px 0; }
    .move-feedback.positive { background: #c8e6c9; color: #1b5e20; }
    .move-feedback.negative { background: #ffcdd2; color: #b71c1c; }

    .history { margin: 16px 0; }
    .history-item { padding: 4px 0; border-bottom: 1px solid #eee; font-size: 0.9em; }

    .game-over-details { text-align: left; }
    .winner-box { padding: 12px; background: #e8f5e9; border-radius: 6px; margin: 12px 0; }
    .score-row {
      display: flex; justify-content: space-between; padding: 6px 0;
      border-bottom: 1px solid #eee;
    }
  `]
})
export class GamePageComponent {

  readonly api = inject(ApiService);
  readonly gameApi = inject(GameService);
  readonly ws = inject(WebSocketService);

  // ══════════════════════════════════════════════════════════════════
  //  STATE SIGNALS
  // ══════════════════════════════════════════════════════════════════

  readonly game = signal<Game | null>(null);
  readonly lastMove = signal<MoveResult | null>(null);
  readonly gameOverData = signal<GameOver | null>(null);
  readonly configurations = signal<ConfigValue[][]>([]);
  readonly chooserAlias = signal<string>('');
  readonly selectedConfig = signal<ConfigValue[]>([]);
  readonly moveHistory = signal<MoveResult[]>([]);
  readonly waitingGames = signal<{ gameId: number; playersJoined: number }[]>([]);

  // Player positions & scores tracked from MOVE_MADE events
  readonly playerPositions = signal<{ [alias: string]: number }>({});
  readonly playerScores = signal<{ [alias: string]: number }>({});

  // ══════════════════════════════════════════════════════════════════
  //  COMPUTED SIGNALS
  // ══════════════════════════════════════════════════════════════════

  readonly myAlias = computed(() => this.api.username() ?? '');

  readonly phase = computed<GamePhase>(() => {
    const g = this.game();
    if (!g) return 'not-started';
    switch (g.status) {
      case 'WAITING': return 'waiting';
      case 'CONFIGURING': return 'playing'; // show config selection in playing slot
      case 'IN_PROGRESS': return 'playing';
      case 'FINISHED': return 'finished';
      default: return 'not-started';
    }
  });

  readonly statusMsg = computed(() => {
    const g = this.game();
    if (!g) return '';
    if (g.status === 'WAITING') return 'Jucatori insuficienti';
    if (g.status === 'CONFIGURING') return 'Jocul poate incepe';
    if (g.status === 'IN_PROGRESS') {
      return this.isMyTurn()
        ? 'Randul tau! Apasa "Genereaza Numar".'
        : 'Randul lui ' + g.currentTurn + '...';
    }
    return '';
  });

  readonly isMyTurn = computed(() => {
    const g = this.game();
    return g?.status === 'IN_PROGRESS' && g.currentTurn === this.myAlias();
  });

  readonly isChooser = computed(() => this.chooserAlias() === this.myAlias());

  readonly playerNames = signal<string[]>([]);
  readonly currentRound = computed(() => this.game()?.currentRound ?? 1);
  readonly totalRounds = computed(() => this.game()?.totalRounds ?? 1);

  readonly trackValues = computed(() => this.selectedConfig().map(c => c.numericValue));

  readonly winnerName = computed(() => {
    const over = this.gameOverData();
    return over ? over.winners.join(', ') : '';
  });

  readonly scoreMap = computed(() => {
    const scores = this.playerScores();
    const map = new Map<string, number>();
    for (const [k, v] of Object.entries(scores)) {
      map.set(k, v);
    }
    return map;
  });

  readonly scoreEntries = computed(() => {
    const over = this.gameOverData();
    if (!over) return [];
    return Object.entries(over.playerScores).sort((a, b) => b[1] - a[1]);
  });

  readonly roundsWonEntries = computed(() => {
    const over = this.gameOverData();
    if (!over) return [];
    return Object.entries(over.roundsWon);
  });

  readonly lastMoveMsg = computed(() => this.lastMove()?.message ?? '');
  readonly lastMovePositive = computed(() => (this.lastMove()?.points ?? 0) >= 0);

  // ══════════════════════════════════════════════════════════════════
  //  CONSTRUCTOR — event listeners
  // ══════════════════════════════════════════════════════════════════

  constructor() {
    effect(() => {
      const event = this.ws.incomingEvent();
      if (!event) return;
      this.handleGameEvent(event);
    });
  }

  // ══════════════════════════════════════════════════════════════════
  //  EVENT HANDLERS
  // ══════════════════════════════════════════════════════════════════

  private handleGameEvent(event: Event): void {
    switch (event.type as EventType) {

      case 'PLAYER_JOINED': {
        const d = event.data as any;
        console.log('Player joined:', d.alias);
        break;
      }

      case 'GAME_SETUP': {
        const setup = event.data as GameSetup;
        this.configurations.set(setup.configurations);
        this.chooserAlias.set(setup.chooserAlias);
        this.playerNames.set(setup.players);
        this.game.update(g => g ? {
          ...g,
          status: 'CONFIGURING' as GameStatus,
          id: setup.gameId ?? g.id
        } : g);
        // Init positions & scores
        const pos: { [k: string]: number } = {};
        const scores: { [k: string]: number } = {};
        for (const p of setup.players) {
          pos[p] = -1;
          scores[p] = 0;
        }
        this.playerPositions.set(pos);
        this.playerScores.set(scores);
        break;
      }

      case 'CONFIG_SELECTED': {
        const d = event.data as any;
        this.selectedConfig.set(d.config);
        this.configurations.set([]);
        break;
      }

      case 'GAME_STARTED': {
        const d = event.data as any;
        this.game.update(g => g ? {
          ...g,
          status: 'IN_PROGRESS' as GameStatus,
          currentTurn: d.currentTurn,
          totalRounds: d.totalRounds
        } : g);
        if (d.players) this.playerNames.set(d.players);
        this.gameOverData.set(null);
        this.lastMove.set(null);
        this.moveHistory.set([]);
        break;
      }

      case 'MOVE_MADE': {
        const move = event.data as MoveResult;
        this.lastMove.set(move);
        this.game.update(g => g ? {
          ...g,
          currentTurn: move.nextTurn,
          currentRound: move.currentRound
        } : g);
        // Update position
        this.playerPositions.update(pos => ({
          ...pos,
          [move.alias]: move.row ?? -1
        }));
        // Update score
        this.playerScores.update(scores => ({
          ...scores,
          [move.alias]: (scores[move.alias] ?? 0) + move.points
        }));
        // If someone was occupied, update their score too
        if (move.occupiedBy && move.positionValue) {
          const halfValue = Math.floor(move.positionValue / 2);
          this.playerScores.update(scores => ({
            ...scores,
            [move.occupiedBy!]: (scores[move.occupiedBy!] ?? 0) + halfValue
          }));
        }
        // Add to history
        this.moveHistory.update(h => [...h, move]);
        break;
      }

      case 'ROUND_ENDED': {
        // Clear move history for next round
        this.moveHistory.set([]);
        this.lastMove.set(null);
        break;
      }

      case 'GAME_OVER': {
        const over = event.data as GameOver;
        this.gameOverData.set(over);
        this.game.update(g => g ? {
          ...g,
          status: 'FINISHED' as GameStatus,
          winner: over.winners.join(', ')
        } : g);
        break;
      }
    }
  }

  // ══════════════════════════════════════════════════════════════════
  //  HELPERS
  // ══════════════════════════════════════════════════════════════════

  configDisplay(config: ConfigValue[]): string {
    return config.map(c => c.numericValue).join(', ');
  }

  playersAtPos(pos: number): string[] {
    const positions = this.playerPositions();
    return Object.entries(positions)
      .filter(([_, p]) => p === pos)
      .map(([alias, _]) => alias);
  }

  trackDisplay(): string {
    return this.selectedConfig().map(c => c.numericValue).join(', ');
  }

  // ══════════════════════════════════════════════════════════════════
  //  ACTIONS
  // ══════════════════════════════════════════════════════════════════

  onCreate(): void {
    this.gameApi.createGame().subscribe(game => {
      this.game.set(game);
      this.gameOverData.set(null);
      this.lastMove.set(null);
      this.moveHistory.set([]);
      this.configurations.set([]);
      this.selectedConfig.set([]);
      this.onJoin(game.id);
    });
  }

  onJoin(gameId: number): void {
    const alias = this.myAlias();
    if (!alias) return;
    this.gameApi.joinGame(gameId, alias).subscribe(game => {
      this.game.set(game);
    });
  }

  loadWaiting(): void {
    this.gameApi.getWaitingGames().subscribe(games => {
      this.waitingGames.set(games.map((g: any) => ({
        gameId: g.gameId ?? g.id,
        playersJoined: g.playersJoined ?? 0,
      })));
    });
  }

  onSelectConfig(index: number): void {
    const g = this.game();
    if (!g) return;
    const config = this.configurations()[index];
    this.gameApi.selectConfig(g.id, index, config).subscribe(game => {
      this.game.set(game);
    });
  }

  onGenerateNumber(): void {
    const g = this.game();
    const alias = this.myAlias();
    if (!g || !alias) return;
    this.gameApi.processMove(g.id, alias, null, null, null).subscribe();
  }
}
