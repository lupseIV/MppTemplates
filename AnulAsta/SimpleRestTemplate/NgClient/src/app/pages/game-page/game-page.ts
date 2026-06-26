import { Component, effect, inject, signal, computed } from '@angular/core';
import { ApiService } from '../../services/api.service';
import { GameService } from '../../services/game.service';
import { WebSocketService } from '../../services/websocket.service';
import {
  Event, EventType, MoveResult, GameOver,
  Game, GameStatus, ConfigItem, ChoiceDto
} from '../../models/models';

// ── Reusable components ─────────────────────────────────────────────────
import { GameStateComponent, GamePhase } from '../../shared/components/game-state/game-state.component';
import { GameGridComponent, GridCell, CellClickEvent } from '../../shared/components/game-grid/game-grid.component';
import { PlayerHandComponent, HandItem, HandSelectEvent } from '../../shared/components/player-hand/player-hand.component';
import { RoundTrackerComponent, RoundResult } from '../../shared/components/round-tracker/round-tracker.component';
import { LeaderboardComponent, LeaderboardEntry } from '../../shared/components/leaderboard/leaderboard.component';
import { ParticipantTableComponent, Participant, ScoreEvent } from '../../shared/components/participant-table/participant-table.component';

/**
 * ══════════════════════════════════════════════════════════════════
 * GAME PAGE — integrates all reusable components.
 *
 * Copy this file, rename, and adapt for your exam subject.
 * Each section is marked with ★ CUSTOMIZE.
 *
 * ── WHAT TO MODIFY ──────────────────────────────────────────────
 *   1. Imports: remove components you don't need
 *   2. Template: keep only the components your subject uses
 *   3. Signal computeds: build the data each component needs
 *   4. Event handlers: wire cellClick/itemSelect/addScore to onMove()
 *   5. setupFromEvent(): parse GAME_SETUP broadcast data
 *   6. processMoveResult(): update local state from MOVE_MADE
 *
 * ── PATTERN REFERENCE ───────────────────────────────────────────
 *   A. Sequential grid:  game-grid + game-state + round-tracker
 *   B. Simultaneous:     player-hand + game-state + leaderboard
 *   C. Config-before:    game-grid (clickable for placement) → game-grid (play)
 *   D. Dealt hand:       player-hand + game-grid
 *   E. Jury/scoring:     participant-table + leaderboard
 * ══════════════════════════════════════════════════════════════════
 */
@Component({
  selector: 'app-game-page',
  standalone: true,
  imports: [
    GameStateComponent,
    GameGridComponent,
    PlayerHandComponent,
    RoundTrackerComponent,
    LeaderboardComponent,
    ParticipantTableComponent,
  ],
  template: `
    <!-- ═══ GAME STATE (always shown) ═══════════════════════════════ -->
    <app-game-state
      [phase]="phase()"
      [statusMsg]="statusMsg()"
      [players]="playerNames()"
      [scores]="scoreMap()"
      [winner]="winnerName()"
      (playAgain)="onCreate()">

      <!-- SLOT: setup (shown in 'not-started' phase) -->
      <div slot="setup">
        <button (click)="onCreate()">Create Game</button>
        @if (waitingGames().length) {
          <h4>Waiting Games</h4>
          @for (g of waitingGames(); track g.gameId) {
            <button (click)="onJoin(g.gameId)">
              Join Game #{{ g.gameId }} ({{ g.playersJoined }} players)
            </button>
          }
        }
        <button (click)="loadWaiting()">Refresh</button>
      </div>

      <!-- SLOT: playing (shown in 'playing' phase) -->
      <div slot="playing">

        <!-- ═══ ROUND TRACKER ═══════════════════════════════════════ -->
        <app-round-tracker
          [currentRound]="currentRound()"
          [totalRounds]="totalRounds()"
          [roundResults]="roundResults()"
          [showResults]="true">
        </app-round-tracker>

        <div class="game-layout">

          <!-- ═══ GAME GRID ═══════════════════════════════════════════ -->
          <!--
            ★ CUSTOMIZE: set [rows]/[cols] or [size], build cells signal.
            Remove if your subject has no grid.
          -->
          <app-game-grid
            [size]="boardSize()"
            [cells]="gridCells()"
            [clickable]="isMyTurn()"
            [label]="gridLabel()"
            (cellClick)="onCellClick($event)">
          </app-game-grid>

          <div class="side-panel">
            <!-- ═══ PLAYER HAND ═══════════════════════════════════════ -->
            <!--
              ★ CUSTOMIZE: populate handItems from dealt cards/letters.
              Remove if your subject has no hand.
            -->
            <app-player-hand
              [items]="handItems()"
              [label]="'Your Hand'"
              [selectable]="isMyTurn()"
              [multiSelect]="false"
              (itemSelect)="onHandSelect($event)">
            </app-player-hand>

            <!-- ═══ PARTICIPANT TABLE ═════════════════════════════════ -->
            <!--
              ★ CUSTOMIZE: for jury/scoring subjects only.
              Remove if not a jury/scoring game.
            -->
            <!--
            <app-participant-table
              [participants]="participants()"
              [juryLabel]="'Score'"
              [minScore]="0"
              [maxScore]="10"
              (addScore)="onAddScore($event)">
            </app-participant-table>
            -->
          </div>
        </div>

        @if (lastMoveMsg()) {
          <p class="move-feedback" [class.positive]="lastMovePositive()" [class.negative]="!lastMovePositive()">
            {{ lastMoveMsg() }}
          </p>
        }
      </div>

      <!-- SLOT: finished (shown in 'finished' phase) -->
      <div slot="finished">
        <app-leaderboard
          [entries]="leaderboardEntries()"
          [columns]="['alias', 'score']"
          [title]="'Final Scores'"
          [highlightAlias]="myAlias()">
        </app-leaderboard>
      </div>
    </app-game-state>
  `,
  styles: [`
    .game-layout { display: flex; gap: 24px; flex-wrap: wrap; margin: 12px 0; }
    .side-panel { display: flex; flex-direction: column; gap: 16px; min-width: 200px; }
    .move-feedback {
      padding: 8px 14px; border-radius: 6px; margin: 8px 0; font-weight: 500;
    }
    .move-feedback.positive { background: #c8e6c9; color: #1b5e20; }
    .move-feedback.negative { background: #ffcdd2; color: #b71c1c; }
    button {
      padding: 8px 16px; margin: 4px; border: 1px solid #ccc;
      border-radius: 4px; cursor: pointer; background: #fff;
    }
    button:hover { background: #e3f2fd; }
  `]
})
export class GamePageComponent {

  // ── Injected services ─────────────────────────────────────────────────
  readonly api = inject(ApiService);
  readonly gameApi = inject(GameService);
  readonly ws = inject(WebSocketService);

  // ══════════════════════════════════════════════════════════════════════
  //  RAW STATE SIGNALS (set by event handlers)
  // ══════════════════════════════════════════════════════════════════════

  readonly game = signal<Game | null>(null);
  readonly lastMove = signal<MoveResult | null>(null);
  readonly gameOverData = signal<GameOver | null>(null);
  readonly hand = signal<ConfigItem[]>([]);
  readonly roundReveals = signal<ChoiceDto[]>([]);
  readonly waitingGames = signal<{ gameId: number; playersJoined: number }[]>([]);

  // ★ CUSTOMIZE: add signals for your subject-specific state
  // readonly categories = signal<string[]>([]);
  // readonly currentLetter = signal('');

  // ── Selected item from player-hand (used for combined grid+hand moves) ─
  readonly selectedHandItem = signal<HandItem | null>(null);

  // ══════════════════════════════════════════════════════════════════════
  //  COMPUTED SIGNALS (feed into component @Inputs)
  // ══════════════════════════════════════════════════════════════════════

  readonly myAlias = computed(() => this.api.username() ?? '');

  readonly phase = computed<GamePhase>(() => {
    const g = this.game();
    if (!g) return 'not-started';
    switch (g.status) {
      case 'WAITING':
      case 'CONFIGURING':
        return 'waiting';
      case 'IN_PROGRESS':
        return 'playing';
      case 'FINISHED':
        return 'finished';
      default:
        return 'not-started';
    }
  });

  readonly statusMsg = computed(() => {
    const g = this.game();
    if (!g) return '';
    if (g.status === 'WAITING') return 'Waiting for players to join...';
    if (g.status === 'CONFIGURING') return 'Submit your configuration.';
    if (g.status === 'IN_PROGRESS') {
      return this.isMyTurn()
        ? 'Your turn!'
        : `Waiting for ${g.currentTurn}...`;
    }
    return '';
  });

  readonly isMyTurn = computed(() => {
    const g = this.game();
    return g?.status === 'IN_PROGRESS' && g.currentTurn === this.myAlias();
  });

  readonly playerNames = computed(() => {
    // ★ CUSTOMIZE: populate from game.players or a separate signal
    return [] as string[];
  });

  readonly currentRound = computed(() => this.game()?.currentRound ?? 1);
  readonly totalRounds = computed(() => this.game()?.totalRounds ?? 1);
  readonly boardSize = computed(() => this.game()?.boardSize ?? 4);

  readonly winnerName = computed(() => this.gameOverData()?.winner ?? '');
  readonly scoreMap = computed(() => {
    const over = this.gameOverData();
    if (!over) return new Map<string, number>();
    // ★ CUSTOMIZE: build a full score map from your data
    return new Map<string, number>([[over.winner, over.totalPoints]]);
  });

  // ── Grid cells ────────────────────────────────────────────────────────
  /**
   * ★ CUSTOMIZE: build this from your game state.
   *
   * Example for Groapa (pit game):
   *   gridCells = computed(() => {
   *     const size = this.boardSize();
   *     const cells: GridCell[][] = [];
   *     for (let r = 0; r < size; r++) {
   *       cells[r] = [];
   *       for (let c = 0; c < size; c++) {
   *         cells[r][c] = { display: '', style: 'default' };
   *       }
   *     }
   *     // Mark revealed cells from moves
   *     for (const m of this.revealedCells()) {
   *       cells[m.row][m.col] = { display: m.result, style: m.result === 'PIT' ? 'hit' : 'selected' };
   *     }
   *     return cells;
   *   });
   */
  readonly gridCells = computed<GridCell[][]>(() => {
    const size = this.boardSize();
    const cells: GridCell[][] = [];
    for (let r = 0; r < size; r++) {
      cells[r] = [];
      for (let c = 0; c < size; c++) {
        cells[r][c] = { display: '', style: 'default' };
      }
    }
    return cells;
  });

  readonly gridLabel = computed(() => 'Game Board');

  // ── Player hand items ─────────────────────────────────────────────────
  /**
   * ★ CUSTOMIZE: convert ConfigItem[] to HandItem[].
   *
   * Example for TOM (letters/words):
   *   handItems = computed(() => this.hand().map(ci => ({
   *     id: ci.id,
   *     display: ci.value,
   *     disabled: ci.used,
   *     style: ci.used ? 'used' : 'default'
   *   })));
   */
  readonly handItems = computed<HandItem[]>(() =>
    this.hand().map(ci => ({
      id: ci.id,
      display: ci.value,
      disabled: ci.used,
      style: ci.used ? 'used' : 'default',
    }))
  );

  // ── Round results ─────────────────────────────────────────────────────
  readonly roundResults = signal<RoundResult[]>([]);

  // ── Move feedback ─────────────────────────────────────────────────────
  readonly lastMoveMsg = computed(() => {
    const m = this.lastMove();
    if (!m) return '';
    return `${m.result}: ${m.message} (${m.points > 0 ? '+' : ''}${m.points} pts)`;
  });
  readonly lastMovePositive = computed(() => (this.lastMove()?.points ?? 0) >= 0);

  // ── Leaderboard (game-over) ───────────────────────────────────────────
  /**
   * ★ CUSTOMIZE: build from your score data.
   * This default just shows the winner.
   */
  readonly leaderboardEntries = computed<LeaderboardEntry[]>(() => {
    const over = this.gameOverData();
    if (!over) return [];
    return [{ alias: over.winner, score: over.totalPoints }];
  });

  // ── Participants (jury/scoring games) ─────────────────────────────────
  // readonly participants = signal<Participant[]>([]);

  // ══════════════════════════════════════════════════════════════════════
  //  CONSTRUCTOR — event listeners
  // ══════════════════════════════════════════════════════════════════════

  constructor() {
    // Broadcast events
    effect(() => {
      const event = this.ws.incomingEvent();
      if (!event) return;
      this.handleGameEvent(event);
    });

    // Player-private events
    effect(() => {
      const event = this.ws.playerEvent();
      if (!event) return;
      this.handlePlayerEvent(event);
    });
  }

  // ══════════════════════════════════════════════════════════════════════
  //  EVENT HANDLERS
  // ══════════════════════════════════════════════════════════════════════

  private handleGameEvent(event: Event): void {
    switch (event.type as EventType) {

      case 'PLAYER_JOINED':
        console.log('Player joined:', event.data);
        break;

      case 'AWAITING_CONFIG':
        this.game.update(g => g ? { ...g, status: 'CONFIGURING' as GameStatus } : g);
        break;

      case 'CONFIG_SUBMITTED':
        console.log('Config submitted by:', event.data);
        break;

      case 'GAME_STARTED':
        this.game.update(g => g ? { ...g, status: 'IN_PROGRESS' as GameStatus } : g);
        this.gameOverData.set(null);
        this.lastMove.set(null);
        this.roundResults.set([]);
        // ★ CUSTOMIZE: parse setup data if your backend sends GAME_SETUP
        // this.setupFromEvent(event.data);
        break;

      case 'MOVE_MADE':
        const move = event.data as MoveResult;
        this.lastMove.set(move);
        this.game.update(g => g ? {
          ...g,
          currentTurn: move.nextTurn,
          currentRound: move.currentRound,
        } : g);
        // ★ CUSTOMIZE: update grid/board state
        // this.processMoveResult(move);
        break;

      case 'ROUND_REVEAL':
        this.roundReveals.set(event.data as ChoiceDto[]);
        break;

      case 'GAME_OVER':
        const over = event.data as GameOver;
        this.gameOverData.set(over);
        this.game.update(g => g ? { ...g, status: 'FINISHED' as GameStatus, winner: over.winner } : g);
        break;
    }
  }

  private handlePlayerEvent(event: Event): void {
    switch (event.type as EventType) {
      case 'HAND_DEALT':
        this.hand.set(event.data as ConfigItem[]);
        break;
    }
  }

  // ══════════════════════════════════════════════════════════════════════
  //  ACTIONS (called from template)
  // ══════════════════════════════════════════════════════════════════════

  onCreate(): void {
    this.gameApi.createGame().subscribe(game => {
      this.game.set(game);
      this.gameOverData.set(null);
      this.lastMove.set(null);
      this.hand.set([]);
      this.roundResults.set([]);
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

  // ── Grid click → move ─────────────────────────────────────────────────
  /**
   * ★ CUSTOMIZE: decide what to send as value.
   *
   * Grid-only:    onCellClick sends (row, col, null)
   * Grid + hand:  onCellClick sends (row, col, selectedHandItem.display)
   * Value-only:   skip this, use onHandSelect → onMove(null, null, value)
   */
  onCellClick(event: CellClickEvent): void {
    const selected = this.selectedHandItem();
    const value = selected ? selected.display : null;
    this.onMove(event.row, event.col, value);
  }

  // ── Hand select ───────────────────────────────────────────────────────
  onHandSelect(event: HandSelectEvent): void {
    this.selectedHandItem.set(event.item);
    // For value-only games (no grid), send move immediately:
    // this.onMove(null, null, event.item.display);
  }

  // ── Participant score (jury games) ────────────────────────────────────
  // onAddScore(event: ScoreEvent): void {
  //   this.onMove(null, null, `${event.participantId}:${event.score}`);
  // }

  // ── Generic move sender ───────────────────────────────────────────────
  private onMove(row: number | null, col: number | null, value: string | null): void {
    const g = this.game();
    const alias = this.myAlias();
    if (!g || !alias) return;
    this.gameApi.processMove(g.id, alias, row, col, value).subscribe();
    // Result arrives via MOVE_MADE WebSocket event
  }
}
