import { Component, effect, inject, OnDestroy, OnInit, signal, computed } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../services/api.service';
import { GameService } from '../../services/game.service';
import { WebSocketService } from '../../services/websocket.service';
import { Event, GameEventType, MoveResult, GameOver, ConfigItem } from '../../models/models';
import { GameStateComponent, GamePhase } from '../game-state/game-state.component';
import { PlayerHandComponent, HandItem, HandSelectEvent } from '../player-hand/player-hand.component';
import { RoundTrackerComponent, RoundResult } from '../round-tracker/round-tracker.component';
import { LeaderboardComponent, LeaderboardEntry } from '../leaderboard/leaderboard.component';

/**
 * Main game component — uses reusable components for all 3 subjects.
 *
 * Adapt per subject:
 *   - Change the input area (text input for words, card selection, letter guess)
 *   - Handle subject-specific events in handleGameEvent()
 *   - Adjust how hand items are displayed and selected
 */
@Component({
  selector: 'app-main',
  imports: [FormsModule, GameStateComponent, PlayerHandComponent, RoundTrackerComponent, LeaderboardComponent],
  template: `
    @if (api.error()) { <p style="color:red">{{ api.error() }}</p> }

    <app-game-state
      [phase]="phase()"
      [statusMsg]="statusMsg()"
      [players]="players()"
      [scores]="scoresMap()"
      [winner]="winner()"
      (playAgain)="onCreate()">

      <!-- SETUP slot: create/join -->
      <div slot="setup">
        <button (click)="onCreate()">Create Game</button>
        <!-- Or join an existing game: -->
        <div style="margin-top: 12px;">
          <input [(ngModel)]="joinGameId" type="number" placeholder="Game ID" style="width: 80px; padding: 6px;" />
          <button (click)="onJoin(joinGameId)" [disabled]="!joinGameId">Join</button>
        </div>
      </div>

      <!-- PLAYING slot: game UI -->
      <div slot="playing">

        <!-- Round tracker -->
        <app-round-tracker
          [currentRound]="currentRound()"
          [totalRounds]="totalRounds()"
          [roundResults]="roundResults()"
          [showResults]="true">
        </app-round-tracker>

        <!-- Your hand (cards / letters / words dealt by server) -->
        @if (handItems().length > 0) {
          <app-player-hand
            [items]="handItems()"
            [label]="'Your Hand'"
            [selectable]="isMyTurn()"
            (itemSelect)="onItemSelect($event)">
          </app-player-hand>
        }

        <!-- Text input for value-based moves (word submission, letter guess) -->
        <div style="margin: 12px 0; display: flex; gap: 8px; align-items: center;">
          <input [(ngModel)]="moveInput" placeholder="Enter value..." style="padding: 8px; width: 200px;" />
          <button (click)="onSubmitMove()" [disabled]="!moveInput">Submit</button>
        </div>

        <!-- Last move result -->
        @if (lastMove()) {
          <p>
            <strong>{{ lastMove()!.alias }}</strong>: {{ lastMove()!.value }}
            → {{ lastMove()!.result }} ({{ lastMove()!.points }} pts)
            @if (lastMove()!.message) { — {{ lastMove()!.message }} }
          </p>
        }

        <!-- Other players' revealed items (read-only) -->
        @if (revealedItems().length > 0) {
          <app-player-hand
            [items]="revealedItems()"
            [label]="'Revealed'"
            [selectable]="false">
          </app-player-hand>
        }
      </div>

      <!-- FINISHED slot: leaderboard -->
      <div slot="finished">
        <app-leaderboard
          [entries]="leaderboardEntries()"
          [columns]="['alias', 'score']"
          [title]="'Final Scores'"
          [highlightAlias]="api.username() || ''">
        </app-leaderboard>
      </div>
    </app-game-state>
  `
})
export class MainComponent implements OnInit, OnDestroy {
  readonly api = inject(ApiService);
  readonly gameApi = inject(GameService);
  readonly ws = inject(WebSocketService);

  // ── State signals ─────────────────────────────────────────────────────
  readonly phase = signal<GamePhase>('not-started');
  readonly statusMsg = signal('');
  readonly players = signal<string[]>([]);
  readonly scores = signal<Record<string, number>>({});
  readonly winner = signal('');
  readonly currentRound = signal(1);
  readonly totalRounds = signal(1);
  readonly roundResults = signal<RoundResult[]>([]);
  readonly lastMove = signal<MoveResult | null>(null);
  readonly hand = signal<ConfigItem[]>([]);
  readonly revealed = signal<ConfigItem[]>([]);
  readonly currentTurn = signal<string | null>(null);
  readonly gameId = signal<number | null>(null);

  // Template state
  moveInput = '';
  joinGameId = 0;

  // ── Computed signals ──────────────────────────────────────────────────

  readonly isMyTurn = computed(() =>
    this.currentTurn() === this.api.username()
  );

  readonly scoresMap = computed(() => {
    const s = this.scores();
    return new Map(Object.entries(s));
  });

  readonly handItems = computed<HandItem[]>(() =>
    this.hand().map(item => ({
      id: item.id,
      display: item.value,
      disabled: item.used,
      style: item.used ? 'used' : 'default'
    }))
  );

  readonly revealedItems = computed<HandItem[]>(() =>
    this.revealed().map(item => ({
      id: item.id,
      display: item.value + (item.owner ? ` (${item.owner})` : ''),
      disabled: true,
      style: 'default'
    }))
  );

  readonly leaderboardEntries = computed<LeaderboardEntry[]>(() => {
    const s = this.scores();
    return Object.entries(s).map(([alias, score]) => ({ alias, score }));
  });

  constructor() {
    effect(() => {
      const event = this.ws.incomingEvent();
      if (!event) return;
      this.handleGameEvent(event);
    });

    effect(() => {
      const event = this.ws.playerEvent();
      if (!event) return;
      this.handlePlayerEvent(event);
    });
  }

  ngOnInit() {}

  ngOnDestroy() {
    this.ws.disconnect();
  }

  // ── Event handlers ────────────────────────────────────────────────────

  private handleGameEvent(event: Event): void {
    const data = event.data as any;

    switch (event.type as GameEventType) {
      case 'PLAYER_JOINED':
        this.players.set(data.players || []);
        this.statusMsg.set(`${data.alias} joined (${data.playerCount} players)`);
        break;

      case 'GAME_STARTED':
        this.phase.set('playing');
        this.players.set(data.players || []);
        this.currentTurn.set(data.currentTurn || null);
        this.gameId.set(data.gameId);
        this.statusMsg.set(data.currentTurn ? `Turn: ${data.currentTurn}` : 'Game started!');
        this.lastMove.set(null);
        break;

      case 'MOVE_MADE':
        this.lastMove.set(data as MoveResult);
        this.currentTurn.set(data.nextTurn || null);
        this.currentRound.set(data.currentRound || this.currentRound());
        this.statusMsg.set(data.nextTurn ? `Turn: ${data.nextTurn}` : '');
        break;

      case 'ROUND_REVEAL':
        this.revealed.set(data as ConfigItem[] || []);
        break;

      case 'GAME_OVER':
        const over = data as GameOver;
        this.phase.set('finished');
        this.winner.set(over.winner);
        this.scores.set(over.scores || {});
        break;
    }
  }

  private handlePlayerEvent(event: Event): void {
    switch (event.type as GameEventType) {
      case 'HAND_DEALT':
        this.hand.set(event.data as ConfigItem[] || []);
        break;
    }
  }

  // ── Actions ───────────────────────────────────────────────────────────

  onCreate(): void {
    this.gameApi.createGame(this.totalRounds()).subscribe((res: any) => {
      this.gameId.set(res.id);
      this.phase.set('waiting');
      this.winner.set('');
      this.scores.set({});
      this.lastMove.set(null);
      this.hand.set([]);
      this.revealed.set([]);
      this.roundResults.set([]);
      // Auto-join
      this.onJoin(res.id);
    });
  }

  onJoin(gameId: number): void {
    const alias = this.api.username();
    if (!alias || !gameId) return;
    this.gameApi.joinGame(gameId, alias).subscribe((res: any) => {
      this.gameId.set(gameId);
      this.players.set(res.players || []);
      if (res.status === 'IN_PROGRESS') {
        this.phase.set('playing');
      } else {
        this.phase.set('waiting');
      }
    });
  }

  onItemSelect(event: HandSelectEvent): void {
    // Card/letter/word picked from hand — submit as move
    const g = this.gameId();
    const alias = this.api.username();
    if (!g || !alias) return;
    this.gameApi.processMove(g, alias, event.item.display).subscribe();
  }

  onSubmitMove(): void {
    const g = this.gameId();
    const alias = this.api.username();
    if (!g || !alias || !this.moveInput) return;
    this.gameApi.processMove(g, alias, this.moveInput).subscribe();
    this.moveInput = '';
  }
}
