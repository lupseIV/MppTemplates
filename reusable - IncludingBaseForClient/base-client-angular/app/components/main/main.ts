import { Component, effect, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { ApiService } from '../../services/api.service';
import { GameService } from '../../services/game.service';
import { WebSocketService } from '../../services/websocket.service';
import {
  Event, GameEventType, MoveResult, GameOver,
  Game, GameStatus, ConfigItem, ChoiceDto
} from '../../models/models';

/**
 * ══════════════════════════════════════════════════════════════════
 * BOILERPLATE MAIN COMPONENT — copy, rename, adapt for your exam.
 *
 * Shows:
 *   1. Game lifecycle via REST (create / join / move)
 *   2. Handling all game events via effect() + signal
 *   3. Patterns A-E commented examples
 *
 * Replace:
 *   - Template with your exam UI (integrate reusable components)
 *   - processMove() call params with your game's input
 *   - Event handlers with your game's specific logic
 * ══════════════════════════════════════════════════════════════════
 */
@Component({
  selector: 'app-main',
  template: `
    <h2>Game</h2>

    @if (api.error()) { <p style="color:red">{{ api.error() }}</p> }

    <!-- WAITING: show create/join -->
    @if (!game() || game()!.status === 'FINISHED') {
      <button (click)="onCreate()">Create Game</button>
      <!-- TODO: show list of waiting games to join -->
    }

    <!-- CONFIGURING: Pattern C — submit config before game starts -->
    @if (game()?.status === 'CONFIGURING') {
      <p>Submit your configuration...</p>
      <!-- TODO: your config UI (boat placement, board setup) -->
      <!-- <button (click)="onSubmitConfig()">Submit Config</button> -->
    }

    <!-- IN_PROGRESS: show game board + controls -->
    @if (game()?.status === 'IN_PROGRESS') {
      <p>Round {{ game()!.currentRound }} / {{ game()!.totalRounds }} — Turn: {{ game()!.currentTurn }}</p>

      <!-- TODO: your game UI here -->
      <!-- Use reusable components: app-game-grid, app-player-hand, app-round-tracker, etc. -->

      @if (lastMove()) {
        <p>Last move: {{ lastMove()!.result }} ({{ lastMove()!.points }} pts) — {{ lastMove()!.message }}</p>
      }
    }

    <!-- FINISHED: show result -->
    @if (gameOver()) {
      <p>Game Over! Winner: {{ gameOver()!.winner }} with {{ gameOver()!.totalPoints }} points</p>
      <button (click)="onCreate()">Play Again</button>
    }

    <!-- Pattern D: show dealt hand -->
    @if (hand().length > 0) {
      <p>Your hand: {{ hand().length }} items</p>
      <!-- TODO: use app-player-hand component -->
    }
  `
})
export class MainComponent implements OnInit, OnDestroy {
  readonly api = inject(ApiService);
  readonly gameApi = inject(GameService);
  readonly ws = inject(WebSocketService);

  // ── Game state signals ────────────────────────────────────────────────
  readonly game = signal<Game | null>(null);
  readonly lastMove = signal<MoveResult | null>(null);
  readonly gameOver = signal<GameOver | null>(null);
  readonly hand = signal<ConfigItem[]>([]);         // Pattern D: dealt items
  readonly roundReveals = signal<ChoiceDto[]>([]);   // Pattern B: simultaneous reveals

  constructor() {
    // ── Broadcast event handler ─────────────────────────────────────────
    effect(() => {
      const event = this.ws.incomingEvent();
      if (!event) return;
      this.handleGameEvent(event);
    });

    // ── Player-private event handler (Pattern D: dealt hand) ────────────
    effect(() => {
      const event = this.ws.playerEvent();
      if (!event) return;
      this.handlePlayerEvent(event);
    });
  }

  ngOnInit() {
    // TODO: load existing game state if reconnecting mid-game
    // this.gameApi.getGame(savedGameId).subscribe(g => this.game.set(g));
  }

  ngOnDestroy() {
    this.ws.disconnect();
  }

  // ══════════════════════════════════════════════════════════════════════
  // EVENT HANDLERS
  // ══════════════════════════════════════════════════════════════════════

  private handleGameEvent(event: Event): void {
    switch (event.type as GameEventType) {

      case 'PLAYER_JOINED':
        // data = alias (string)
        console.log('Player joined:', event.data);
        break;

      case 'AWAITING_CONFIG':
        // data = gameId — Pattern C: transition to config UI
        this.game.update(g => g ? { ...g, status: 'CONFIGURING' as GameStatus } : g);
        break;

      case 'CONFIG_SUBMITTED':
        // data = alias — another player submitted config
        console.log('Config submitted by:', event.data);
        break;

      case 'GAME_STARTED':
        // data = gameId — game is now IN_PROGRESS
        this.game.update(g => g ? { ...g, status: 'IN_PROGRESS' as GameStatus } : g);
        this.gameOver.set(null);
        this.lastMove.set(null);
        break;

      case 'MOVE_MADE':
        // data = MoveResult
        const move = event.data as MoveResult;
        this.lastMove.set(move);
        this.game.update(g => g ? {
          ...g,
          currentTurn: move.nextTurn,
          currentRound: move.currentRound
        } : g);
        // TODO: update your board/grid state from move.row, move.col, move.result
        break;

      case 'ROUND_REVEAL':
        // data = Choice[] — Pattern B: all simultaneous moves revealed
        this.roundReveals.set(event.data as ChoiceDto[]);
        // TODO: show all players' choices side by side
        break;

      case 'GAME_OVER':
        // data = GameOver
        const over = event.data as GameOver;
        this.gameOver.set(over);
        this.game.update(g => g ? { ...g, status: 'FINISHED' as GameStatus, winner: over.winner } : g);
        break;
    }
  }

  private handlePlayerEvent(event: Event): void {
    switch (event.type as GameEventType) {

      case 'HAND_DEALT':
        // data = ConfigItem[] — Pattern D: server dealt your hand
        this.hand.set(event.data as ConfigItem[]);
        break;

      // Add other private events as needed
    }
  }

  // ══════════════════════════════════════════════════════════════════════
  // ACTIONS — called from template
  // ══════════════════════════════════════════════════════════════════════

  onCreate(): void {
    this.gameApi.createGame().subscribe(game => {
      this.game.set(game);
      this.gameOver.set(null);
      this.lastMove.set(null);
      this.hand.set([]);
      // Auto-join for single-player:
      this.onJoin(game.id);
    });
  }

  onJoin(gameId: number): void {
    const alias = this.api.username();
    if (!alias) return;
    this.gameApi.joinGame(gameId, alias).subscribe(game => {
      this.game.set(game);
    });
  }

  /**
   * ★ CUSTOMIZE — pass your game's move data.
   *
   * Grid games:     onMove(row, col, null)
   * Value games:    onMove(null, null, value)
   * Combined:       onMove(row, col, value)
   */
  onMove(row: number | null, col: number | null, value: string | null): void {
    const g = this.game();
    const alias = this.api.username();
    if (!g || !alias) return;
    this.gameApi.processMove(g.id, alias, row, col, value).subscribe();
    // Result arrives via MOVE_MADE WebSocket event
  }

  // ── Pattern C: submit config ──────────────────────────────────────────
  // onSubmitConfig(): void {
  //   const g = this.game();
  //   const alias = this.api.username();
  //   if (!g || !alias) return;
  //   const positions = [[0,0], [0,1], [0,2]]; // TODO: get from your config UI
  //   this.gameApi.submitConfig(g.id, alias, positions).subscribe();
  // }
}
