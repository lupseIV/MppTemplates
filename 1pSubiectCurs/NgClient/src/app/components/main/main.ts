import { Component, effect, inject, OnDestroy, signal } from '@angular/core';
import { ApiService } from '../../services/api.service';
import { WebSocketService } from '../../services/websocket.service';
import { Event } from '../../models/models';

// ── DTOs matching PozitiiService records ─────────────────────────────────────

interface PositionInfo {
  index: number;
  value: number;
}

interface StartResponse {
  gameId: number;
  alias: string;
  money: number;
  positions: PositionInfo[];
}

interface GenerateResponse {
  roll: number;
  newPosition: number;
  result: string;        // "PAID" | "VISITED"
  passedStart: boolean;
  moneyDelta: number;
  totalMoney: number;
  movesUsed: number;
  gameOver: boolean;
}

interface LeaderboardEntry {
  alias: string;
  startedAt: string;
  money: number;
}

@Component({
  selector: 'app-main',
  template: `
    <h2>Joc Poziții</h2>

    @if (api.error()) { <p style="color:red">{{ api.error() }}</p> }

    <!-- START SCREEN -->
    @if (!gameId()) {
      <button (click)="onStart()">Start Joc</button>
    }

    <!-- GAME IN PROGRESS -->
    @if (gameId() && !isGameOver()) {
      <div class="info">
        <p><strong>Bani: {{ money() }} lei</strong></p>
        <p>Mutări: {{ movesUsed() }} / 3</p>
      </div>

      <div class="positions">
        @for (pos of positions(); track pos.index) {
          <div class="pos"
               [class.current]="currentPos() === pos.index"
               [class.visited]="visited().has(pos.index)">
            <div class="pos-value">{{ pos.value }} lei</div>
            <div class="pos-label">{{ pos.index + 1 }}</div>
          </div>
        }
      </div>

      @if (lastRoll()) {
        <p class="result">
          Ai generat <strong>{{ lastRoll() }}</strong> →
          Poziția {{ currentPos()! + 1 }}:
          @if (lastResult() === 'PAID') {
            <span style="color:red">Ai plătit {{ positions()[currentPos()!].value }} lei</span>
          } @else {
            <span style="color:gray">Deja vizitată</span>
          }
          @if (lastPassedStart()) {
            <span style="color:green"> (+5 lei trecere start)</span>
          }
        </p>
      }

      <button (click)="onGenerate()" [disabled]="movesUsed() >= 3">
        Generează Număr
      </button>
    }

    <!-- GAME OVER -->
    @if (isGameOver()) {
      <div class="game-over">
        <h3>Joc terminat!</h3>
        <p>Suma finală: <strong>{{ money() }} lei</strong></p>
        <button (click)="onStart()">Joc Nou</button>
      </div>
    }

    <!-- LEADERBOARD (always visible) -->
    @if (leaderboard().length > 0) {
      <h3>Clasament</h3>
      <table>
        <thead>
          <tr><th>#</th><th>Alias</th><th>Data</th><th>Suma</th></tr>
        </thead>
        <tbody>
          @for (entry of leaderboard(); track entry.alias + entry.startedAt; let i = $index) {
            <tr>
              <td>{{ i + 1 }}</td>
              <td>{{ entry.alias }}</td>
              <td>{{ entry.startedAt }}</td>
              <td>{{ entry.money }} lei</td>
            </tr>
          }
        </tbody>
      </table>
    }
  `,
  styles: `
    .positions { display: flex; gap: 12px; margin: 16px 0; }
    .pos {
      border: 2px solid #ccc; border-radius: 8px; padding: 12px 16px;
      text-align: center; min-width: 60px;
    }
    .pos.current { border-color: #2196f3; background: #e3f2fd; }
    .pos.visited { border-color: #ff9800; background: #fff3e0; }
    .pos.current.visited { border-color: #4caf50; background: #e8f5e9; }
    .pos-value { font-size: 1.2em; font-weight: bold; }
    .pos-label { font-size: 0.8em; color: #666; margin-top: 4px; }
    .info { margin: 12px 0; }
    .result { margin: 8px 0; padding: 8px; background: #f5f5f5; border-radius: 4px; }
    .game-over { padding: 16px; background: #e8f5e9; border-radius: 8px; margin: 16px 0; }
    table { border-collapse: collapse; width: 100%; margin-top: 8px; }
    th, td { border: 1px solid #ddd; padding: 8px; text-align: left; }
    th { background: #f5f5f5; }
    button { padding: 10px 20px; margin: 8px 0; cursor: pointer; }
  `
})
export class MainComponent implements OnDestroy {
  readonly api = inject(ApiService);
  readonly ws = inject(WebSocketService);

  // Game state
  readonly gameId = signal<number | null>(null);
  readonly positions = signal<PositionInfo[]>([]);
  readonly money = signal(START_MONEY);
  readonly currentPos = signal<number | null>(null);
  readonly visited = signal<Set<number>>(new Set());
  readonly movesUsed = signal(0);
  readonly isGameOver = signal(false);

  // Last move display
  readonly lastRoll = signal<number | null>(null);
  readonly lastResult = signal<string | null>(null);
  readonly lastPassedStart = signal(false);

  // Leaderboard
  readonly leaderboard = signal<LeaderboardEntry[]>([]);

  constructor() {
    // Refresh leaderboard when any game finishes (including other players)
    effect(() => {
      const event = this.ws.incomingEvent();
      if (!event) return;
      if (event.type === 'GAME_OVER') {
        this.loadLeaderboard();
      }
    });

    // Load leaderboard on init
    this.loadLeaderboard();
  }

  ngOnDestroy() {
    this.ws.disconnect();
  }

  // ── Actions ───────────────────────────────────────────────────────────

  onStart(): void {
    const alias = this.api.username();
    if (!alias) return;

    this.api.post<StartResponse>('/game/start', { alias }).subscribe(res => {
      this.gameId.set(res.gameId);
      this.positions.set(res.positions);
      this.money.set(res.money);
      this.currentPos.set(null);
      this.visited.set(new Set());
      this.movesUsed.set(0);
      this.isGameOver.set(false);
      this.lastRoll.set(null);
      this.lastResult.set(null);
      this.lastPassedStart.set(false);
    });
  }

  onGenerate(): void {
    const id = this.gameId();
    const alias = this.api.username();
    if (!id || !alias) return;

    this.api.post<GenerateResponse>(`/game/${id}/generate`, { alias }).subscribe(res => {
      this.lastRoll.set(res.roll);
      this.lastResult.set(res.result);
      this.lastPassedStart.set(res.passedStart);
      this.currentPos.set(res.newPosition);
      this.money.set(res.totalMoney);
      this.movesUsed.set(res.movesUsed);

      // Track visited
      this.visited.update(v => {
        const next = new Set(v);
        next.add(res.newPosition);
        return next;
      });

      if (res.gameOver) {
        this.isGameOver.set(true);
        this.loadLeaderboard();
      }
    });
  }

  private loadLeaderboard(): void {
    this.api.get<LeaderboardEntry[]>('/game/leaderboard').subscribe(data => {
      this.leaderboard.set(data);
    });
  }
}

const START_MONEY = 50;
