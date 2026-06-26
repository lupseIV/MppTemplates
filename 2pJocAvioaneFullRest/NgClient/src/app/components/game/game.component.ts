import { Component, inject, signal, OnInit, OnDestroy, ChangeDetectorRef } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { WebSocketService } from '../../services/websocket.service';
import { StateService } from '../../services/state.service';
import { WsGameStart, WsGuessResult, WsGameEnd } from '../../models/models';

type Phase = 'setup' | 'waiting' | 'playing' | 'finished';

interface Cell {
  isPlane: boolean;
  guessed: boolean;
  hit: boolean;
}

@Component({
  selector: 'app-game',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <div style="padding:24px;max-width:700px;margin:0 auto">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px">
        <h2>Avioane — {{ username }}</h2>
        <a routerLink="/history" style="color:#1976d2">Game History</a>
      </div>

      <!-- SETUP PHASE -->
      @if (phase() === 'setup') {
        <div style="border:1px solid #ccc;border-radius:8px;padding:16px;margin-bottom:16px">
          <h3>Place your airplane (rows/cols 0–2)</h3>
          <label>Row: <input type="number" [(ngModel)]="planeRow" min="0" max="2" style="width:60px;margin:0 8px" /></label>
          <label>Col: <input type="number" [(ngModel)]="planeCol" min="0" max="2" style="width:60px;margin:0 8px" /></label>
          <button (click)="onSetPosition()"
                  style="padding:6px 16px;background:#1976d2;color:white;border:none;border-radius:4px;cursor:pointer">
            Set Position
          </button>
        </div>
      }

      <!-- WAITING PHASE -->
      @if (phase() === 'waiting') {
        <p style="color:#888;font-style:italic">Waiting for an opponent to join...</p>
      }

      <!-- PLAYING PHASE -->
      @if (phase() === 'playing') {
        <p><strong>Opponent:</strong> {{ opponent() }}</p>
        <p><strong>Turn:</strong> {{ currentTurn() === username ? '✅ Your turn' : '⏳ ' + currentTurn() + "'s turn" }}</p>

        <div style="display:flex;gap:32px;margin-top:16px">
          <!-- My board -->
          <div>
            <h4>My Board</h4>
            <div style="display:grid;grid-template-columns:repeat(3,52px);gap:4px">
              @for (row of rows; track row) {
                @for (col of cols; track col) {
                  <div [style]="myBoardStyle(row, col)"
                       style="width:52px;height:52px;border:1px solid #999;display:flex;align-items:center;justify-content:center;font-size:20px">
                    {{ myBoardIcon(row, col) }}
                  </div>
                }
              }
            </div>
          </div>

          <!-- Opponent board -->
          <div>
            <h4>Opponent Board — click to guess</h4>
            <div style="display:grid;grid-template-columns:repeat(3,52px);gap:4px">
              @for (row of rows; track row) {
                @for (col of cols; track col) {
                  <div (click)="onGuess(row, col)"
                       [style]="oppBoardStyle(row, col)"
                       style="width:52px;height:52px;border:1px solid #999;display:flex;align-items:center;justify-content:center;font-size:20px;cursor:pointer">
                    {{ oppBoardIcon(row, col) }}
                  </div>
                }
              }
            </div>
          </div>
        </div>
      }

      <!-- FINISHED PHASE -->
      @if (phase() === 'finished') {
        <div style="text-align:center;padding:32px">
          <h3>Game Over!</h3>
          <p style="font-size:20px">{{ winner() === username ? '🏆 You won!' : '😞 ' + winner() + ' won.' }}</p>
          <button (click)="resetGame()"
                  style="padding:8px 24px;background:#1976d2;color:white;border:none;border-radius:4px;cursor:pointer;margin-top:16px">
            Play Again
          </button>
        </div>
      }

      @if (statusMsg()) {
        <p style="color:#555;margin-top:12px">{{ statusMsg() }}</p>
      }
    </div>
  `
})
export class GameComponent implements OnInit, OnDestroy {
  private ws  = inject(WebSocketService);
  private state = inject(StateService);
  private router = inject(Router);
  private cdr = inject(ChangeDetectorRef);

  readonly rows = [0, 1, 2];
  readonly cols = [0, 1, 2];

  username = '';
  phase       = signal<Phase>('setup');
  opponent    = signal('');
  currentTurn = signal('');
  winner      = signal('');
  statusMsg   = signal('');

  planeRow = 0;
  planeCol = 0;

  myBoard: Cell[][] = this.emptyBoard();
  oppBoard: Cell[][] = this.emptyBoard();

  ngOnInit() {
    this.username = this.state.username();
    if (!this.username) { this.router.navigate(['/login']); return; }

    this.ws.subscribe<any>('/user/queue/notify',       msg => this.run(() => this.handleNotify(msg)));
    this.ws.subscribe<any>('/user/queue/game-start',   msg => this.run(() => this.handleGameStart(msg)));
    this.ws.subscribe<any>('/user/queue/guess-result', msg => this.run(() => this.handleGuessResult(msg)));
    this.ws.subscribe<any>('/user/queue/game-end',     msg => this.run(() => this.handleGameEnd(msg)));
    this.ws.subscribe<any>('/user/queue/error',        msg => this.run(() => this.statusMsg.set(msg.msg)));
  }

  ngOnDestroy() { this.ws.disconnect(); }

  // Run callback then force change detection (WS callbacks are outside Angular zone)
  private run(fn: () => void) { fn(); this.cdr.detectChanges(); }

  // ── Actions ───────────────────────────────────────────────────────────────

  onSetPosition() {
    const row = +this.planeRow, col = +this.planeCol;
    if (row < 0 || row > 2 || col < 0 || col > 2) {
      this.statusMsg.set('Row and col must be 0–2'); return;
    }
    this.myBoard[row][col].isPlane = true;
    this.ws.send('action', { type: 'SET_POSITION', username: this.username, row, col });
    this.phase.set('waiting');
    this.statusMsg.set('');
  }

  onGuess(row: number, col: number) {
    if (this.phase() !== 'playing') return;
    if (this.currentTurn() !== this.username) { this.statusMsg.set('Not your turn!'); return; }
    if (this.oppBoard[row][col].guessed) { this.statusMsg.set('Already guessed that cell!'); return; }
    this.ws.send('action', { type: 'GUESS', username: this.username, row, col });
  }

  resetGame() {
    this.phase.set('setup'); this.opponent.set(''); this.currentTurn.set('');
    this.winner.set(''); this.statusMsg.set('');
    this.myBoard = this.emptyBoard(); this.oppBoard = this.emptyBoard();
  }

  // ── WS handlers ──────────────────────────────────────────────────────────

  private handleNotify(msg: any) {
    this.statusMsg.set(msg.msg ?? '');
  }

  private handleGameStart(msg: WsGameStart) {
    this.opponent.set(msg.opponent);
    this.currentTurn.set(msg.firstTurn);
    this.phase.set('playing');
    this.statusMsg.set(msg.firstTurn === this.username ? 'Game started! Your turn first.' : 'Game started! ' + msg.firstTurn + ' goes first.');
  }

  private handleGuessResult(msg: WsGuessResult) {
    const board = msg.guesser === this.username ? this.oppBoard : this.myBoard;
    board[msg.row][msg.col].guessed = true;
    board[msg.row][msg.col].hit = msg.hit;
    if (!msg.hit) {
      this.currentTurn.set(msg.nextTurn);
      this.statusMsg.set(msg.guesser === this.username ? 'Miss! Opponent\'s turn.' : msg.guesser + ' missed. Your turn!');
    } else {
      this.statusMsg.set(msg.guesser === this.username ? 'HIT! 🎯' : msg.guesser + ' hit your plane! 💥');
    }
  }

  private handleGameEnd(msg: WsGameEnd) {
    this.winner.set(msg.winner);
    this.phase.set('finished');
  }

  // ── Board helpers ────────────────────────────────────────────────────────

  private emptyBoard(): Cell[][] {
    return Array.from({length:3}, () => Array.from({length:3}, () => ({isPlane:false, guessed:false, hit:false})));
  }

  myBoardStyle(row: number, col: number): string {
    const c = this.myBoard[row][col];
    if (c.hit)     return 'background:#ffcdd2';
    if (c.isPlane) return 'background:#bbdefb';
    return 'background:#f5f5f5';
  }

  myBoardIcon(row: number, col: number): string {
    const c = this.myBoard[row][col];
    if (c.hit)     return '💥';
    if (c.isPlane) return '✈️';
    return '';
  }

  oppBoardStyle(row: number, col: number): string {
    const c = this.oppBoard[row][col];
    if (c.hit)     return 'background:#ffcdd2';
    if (c.guessed) return 'background:#e0e0e0';
    return 'background:#f5f5f5';
  }

  oppBoardIcon(row: number, col: number): string {
    const c = this.oppBoard[row][col];
    if (c.hit)     return '💥';
    if (c.guessed) return '○';
    return '?';
  }
}
