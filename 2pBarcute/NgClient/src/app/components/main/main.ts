import { Component, effect, inject, OnDestroy, OnInit, signal, untracked } from '@angular/core';
import { ApiService } from '../../services/api.service';
import { GameService } from '../../services/game.service';
import { WebSocketService } from '../../services/websocket.service';
import { Event, GameOver, MoveResult } from '../../models/models';
import { CellClickEvent, GameGridComponent, GridCell } from '../game-grid/game-grid';
import { LeaderboardComponent, LeaderboardEntry } from '../leaderboard.component/leaderboard.component';

interface Coordinate {
  row: number;
  col: number;
}

// Shape of GAME_STARTED data from server
interface GameStartedData {
  id: number;
  status: string;
  player1: string;
  player2: string;
  currentTurn: string;
  boardSize: number;
}

// Local game state
interface GameState {
  id: number;
  status: string;
  player1: string;
  player2: string;
  currentTurn: string | null;
  winner: string | null;
  boardSize: number;
}

@Component({
  selector: 'app-main',
  standalone: true,
  imports: [GameGridComponent, LeaderboardComponent],
  template: `
    <h2>Joc Barcute</h2>

    @if (api.error()) { <p style="color:red">{{ api.error() }}</p> }

    @if (!game() && !waitingForMatch()) {
      <div class="lobby">
        <button (click)="onCreate()">Creaza Joc Nou</button>
      </div>
    }

    @if (waitingForMatch() && !game()) {
      <div class="setup-phase" style="text-align: center; margin-top: 20px;">
        <h3>Plaseaza barcuta</h3>
        <p>Alege exact 2 celule vecine (orizontal sau vertical) pe tabla ta</p>

        <app-game-grid
          [size]="4"
          [cells]="myBoardCells()"
          [clickable]="!configSubmitted()"
          [label]="'Configurare Barcuta Ta'"
          (cellClick)="placeBoatSegment($event)">
        </app-game-grid>

        <div class="actions" style="margin-top: 15px;">
          <button (click)="resetSelection()" [disabled]="selectedCoordinates.length === 0 || configSubmitted()">
            Reseteaza
          </button>
          <button (click)="submitPlacement()" [disabled]="selectedCoordinates.length !== 2 || configSubmitted()">
            Confirma si pornire joc
          </button>
        </div>

        @if (errorMessage) {
          <p style="color: red; font-weight: bold;">{{ errorMessage }}</p>
        }
      </div>
    }

    @if (game()?.status === 'IN_PROGRESS') {
      <div class="gameplay-phase" style="text-align: center; margin-top: 20px;">
        <div style="background: #eee; padding: 10px; margin-bottom: 15px; border-radius: 5px;">
          <h4>
            @if (isMyTurn()) {
              <span style="color: green; font-weight: bold;">Este randul tau! Ataca inamicul.</span>
            } @else {
              <span style="color: #666;">Asteapta mutarea celuilalt jucator...</span>
            }
          </h4>
          <p>Jucator 1: {{ game()?.player1 }} | Jucator 2: {{ game()?.player2 }}</p>
        </div>

        <div style="display: flex; gap: 40px; justify-content: center; flex-wrap: wrap;">
          <app-game-grid
            [size]="4"
            [cells]="opponentBoardCells()"
            [clickable]="isMyTurn()"
            [label]="'Ataca Radar Inamic'"
            (cellClick)="fireTorpedo($event)">
          </app-game-grid>

          <app-game-grid
            [size]="4"
            [cells]="myBoardCells()"
            [clickable]="false"
            [label]="'Flota Ta'">
          </app-game-grid>
        </div>
      </div>
    }

    @if (game()?.status === 'FINISHED' || gameOver()) {
      <div class="game-over-screen" style="text-align: center; padding: 20px;">
        <h3 style="color: green;">Joc Finalizat!</h3>
        <p>Castigator: <strong>{{ game()?.winner || gameOver()?.winner }}</strong></p>

        <hr style="margin: 20px 0; border: 0; border-top: 1px solid #ccc;" />

        <div style="max-width: 500px; margin: 0 auto; text-align: left;">
          <app-leaderboard
            [entries]="leaderboardData()"
            [columns]="['alias', 'attempts', 'winner']"
            [title]="'Istoric Jocuri'"
            [sortBy]="'attempts'"
            [sortDir]="'asc'"
            [highlightAlias]="api.username() || ''">
          </app-leaderboard>
        </div>

        <button (click)="resetToLobby()" style="margin-top: 20px;">Inapoi in Meniu</button>
      </div>
    }
  `
})
export class MainComponent implements OnInit, OnDestroy {
  readonly api = inject(ApiService);
  readonly gameApi = inject(GameService);
  readonly ws = inject(WebSocketService);

  readonly game = signal<GameState | null>(null);
  readonly gameOver = signal<GameOver | null>(null);
  readonly leaderboardData = signal<LeaderboardEntry[]>([]);
  readonly waitingForMatch = signal(false);
  readonly configSubmitted = signal(false);

  selectedCoordinates: Coordinate[] = [];
  errorMessage: string | null = null;
  private currentGameId: number | null = null;

  isMyTurn = signal<boolean>(false);

  myBoardCells = signal<GridCell[][]>(this.createEmptyGrid(4));
  opponentBoardCells = signal<GridCell[][]>(this.createEmptyGrid(4));

  constructor() {
    effect(() => {
      const event = this.ws.incomingEvent();
      if (!event) return;
      untracked(() => this.handleGameEvent(event));
    });

    effect(() => {
      const event = this.ws.playerEvent();
      if (!event) return;
      untracked(() => this.handlePlayerEvent(event));
    });
  }

  ngOnInit() {}

  ngOnDestroy() {
    this.ws.disconnect();
  }

  private handleGameEvent(event: Event): void {
    const currentAlias = this.api.username();

    switch (event.type) {
      case 'GAME_STARTED': {
        const data = event.data as GameStartedData;
        // Only handle if this event is for us
        if (data.player1 !== currentAlias && data.player2 !== currentAlias) return;

        const gameState: GameState = {
          id: data.id,
          status: 'IN_PROGRESS',
          player1: data.player1,
          player2: data.player2,
          currentTurn: data.currentTurn,
          winner: null,
          boardSize: data.boardSize
        };
        this.game.set(gameState);
        this.currentGameId = data.id;
        this.isMyTurn.set(data.currentTurn === currentAlias);
        this.waitingForMatch.set(false);

        // Reset opponent board for gameplay
        this.opponentBoardCells.set(this.createEmptyGrid(4));
        break;
      }

      case 'MOVE_MADE': {
        const move = event.data as MoveResult;
        // Only handle if this is our game
        if (move.gameId !== this.currentGameId) return;

        this.isMyTurn.set(move.nextTurn === currentAlias);

        if (move.alias === currentAlias) {
          // Our guess - update opponent board
          const matrix = this.opponentBoardCells();
          matrix[move.row!][move.col!] = {
            display: move.result === 'HIT' ? 'X' : 'O',
            style: move.result === 'HIT' ? 'hit' : 'miss'
          };
          this.opponentBoardCells.set([...matrix]);
        } else {
          // Opponent's guess - update my board
          const matrix = this.myBoardCells();
          matrix[move.row!][move.col!] = {
            ...matrix[move.row!][move.col!],
            display: move.result === 'HIT' ? 'X' : matrix[move.row!][move.col!].display || 'O',
            style: move.result === 'HIT' ? 'hit' : (matrix[move.row!][move.col!].style === 'ship' ? 'ship' : 'highlight')
          };
          this.myBoardCells.set([...matrix]);
        }
        break;
      }

      case 'GAME_OVER': {
        const go = event.data as GameOver;
        if (go.gameId !== this.currentGameId) return;

        this.gameOver.set(go);
        const g = this.game();
        if (g) {
          this.game.set({ ...g, status: 'FINISHED', winner: go.winner });
        }
        this.loadLeaderboard();
        break;
      }
    }
  }

  private handlePlayerEvent(event: Event): void {
    if (event.type === 'BOAT_POSITIONS') {
      // Server sends our boat positions back when game starts
      const data = event.data as { gameId: number; positions: { row: number; col: number }[] };
      const matrix = this.createEmptyGrid(4);
      for (const pos of data.positions) {
        matrix[pos.row][pos.col] = { display: 'B', style: 'ship' };
      }
      this.myBoardCells.set(matrix);
    }
  }

  private loadLeaderboard() {
    const currentAlias = this.api.username();
    if (!currentAlias) return;

    this.gameApi.getPlayerGames(currentAlias).subscribe((historyGames: any[]) => {
      const entries: LeaderboardEntry[] = historyGames.map(g => {
        const isP1 = g.player1 === currentAlias;
        return {
          alias: isP1 ? g.player2 : g.player1,
          attempts: isP1 ? g.attemptsPlayer1 : g.attemptsPlayer2,
          winner: g.winner || 'Draw'
        };
      });
      this.leaderboardData.set(entries);
    });
  }

  placeBoatSegment(event: CellClickEvent) {
    this.errorMessage = null;

    const existingIndex = this.selectedCoordinates.findIndex(c => c.row === event.row && c.col === event.col);
    if (existingIndex !== -1) {
      this.selectedCoordinates.splice(existingIndex, 1);
      this.syncMyBoardMatrix();
      return;
    }

    if (this.selectedCoordinates.length >= 2) {
      this.errorMessage = "O barcuta ocupa exact 2 pozitii vecine!";
      return;
    }

    if (this.selectedCoordinates.length === 1) {
      const first = this.selectedCoordinates[0];
      const isAdjacent = (Math.abs(first.row - event.row) === 0 && Math.abs(first.col - event.col) === 1) ||
        (Math.abs(first.row - event.row) === 1 && Math.abs(first.col - event.col) === 0);

      if (!isAdjacent) {
        this.errorMessage = "Pozitiile alese trebuie sa fie vecine consecutive!";
        return;
      }
    }

    this.selectedCoordinates.push({ row: event.row, col: event.col });
    this.syncMyBoardMatrix();
  }

  private syncMyBoardMatrix(): void {
    const matrix = this.createEmptyGrid(4);
    this.selectedCoordinates.forEach(c => {
      matrix[c.row][c.col] = { display: 'B', style: 'ship' };
    });
    this.myBoardCells.set(matrix);
  }

  fireTorpedo(event: CellClickEvent) {
    const activeGame = this.game();
    const alias = this.api.username();
    if (!activeGame || !alias) return;

    // Prevent clicking already-guessed cells
    const cell = this.opponentBoardCells()[event.row][event.col];
    if (cell.style === 'hit' || cell.style === 'miss') return;

    this.gameApi.processMove(activeGame.id, alias, event.row, event.col, '').subscribe();
  }

  submitPlacement() {
    const alias = this.api.username();
    if (!alias || this.selectedCoordinates.length !== 2 || !this.currentGameId) return;

    const positionsPayload = this.selectedCoordinates.map(c => [c.row, c.col]);

    this.configSubmitted.set(true);
    this.gameApi.addPositionConfig(this.currentGameId, positionsPayload, alias, null).subscribe({
      next: () => {
        this.errorMessage = "Configuratie trimisa! Se asteapta oponentul...";
      },
      error: (err) => {
        this.configSubmitted.set(false);
        this.errorMessage = "Eroare: " + err.message;
      }
    });
  }

  resetSelection() {
    this.selectedCoordinates = [];
    this.errorMessage = null;
    this.myBoardCells.set(this.createEmptyGrid(4));
  }

  onCreate(): void {
    this.gameApi.createGame().subscribe(game => {
      this.currentGameId = game.id;
      this.gameOver.set(null);
      this.configSubmitted.set(false);
      this.resetSelection();
      this.opponentBoardCells.set(this.createEmptyGrid(4));
      this.waitingForMatch.set(true);

      // Join the game we just created
      const alias = this.api.username();
      if (alias) {
        this.gameApi.joinGame(game.id, alias).subscribe();
      }
    });
  }

  resetToLobby() {
    this.game.set(null);
    this.gameOver.set(null);
    this.leaderboardData.set([]);
    this.waitingForMatch.set(false);
    this.configSubmitted.set(false);
    this.currentGameId = null;
    this.resetSelection();
  }

  private createEmptyGrid(size: number): GridCell[][] {
    return Array.from({ length: size }, () =>
      Array.from({ length: size }, () => ({ display: '', style: 'empty' }))
    );
  }
}
