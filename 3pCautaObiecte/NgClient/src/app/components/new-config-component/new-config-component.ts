import {Component, effect, inject, signal} from '@angular/core';
import {FormsModule} from '@angular/forms';
import {ApiService} from '../../services/api.service';
import {
  GameDto, GameStartDto, GuessRequest, GuessResultDto,
  RoundResultDto, ScoreDto
} from '../../models/models';
import {WebSocketService} from '../../services/websocket.service';

type Phase = 'setup' | 'waiting' | 'playing' | 'finished';

@Component({
  selector: 'app-new-config-component',
  imports: [FormsModule],
  template: `
    @if (statusMsg()) {
      <p style="color:#555;margin-top:12px"><em>{{ statusMsg() }}</em></p>
    }

    @if (errorMsg()) {
      <p style="color:red">{{ errorMsg() }}</p>
    }

    <!-- ═══ SETUP: place 3 objects ═══ -->
    @if (phase() === 'setup') {
      <div style="border:1px solid #ccc;border-radius:8px;padding:16px;margin-bottom:16px">
        <h3>Alege 3 pozitii pentru obiectele tale (1–9)</h3>
        <label>Poz 1: <input type="number" [(ngModel)]="pos1" min="1" max="9" style="width:60px;margin:0 8px"/></label>
        <label>Poz 2: <input type="number" [(ngModel)]="pos2" min="1" max="9" style="width:60px;margin:0 8px"/></label>
        <label>Poz 3: <input type="number" [(ngModel)]="pos3" min="1" max="9" style="width:60px;margin:0 8px"/></label>
        <button (click)="onSetPosition()"
                style="padding:6px 16px;background:#1976d2;color:white;border:none;border-radius:4px;cursor:pointer;margin-left:8px">
          Start Joc
        </button>
      </div>
    }

    <!-- ═══ WAITING: for other players ═══ -->
    @if (phase() === 'waiting') {
      @if (game()) {
        <p><strong>Game Status:</strong> {{ game()!.status }}</p>
        <p><strong>Players ({{ game()!.players.length }}/3):</strong> {{ game()!.players.join(', ') }}</p>
      }
      <p style="color:#888;font-style:italic">Waiting for players to join...</p>
    }

    <!-- ═══ PLAYING: guess phase ═══ -->
    @if (phase() === 'playing') {
      <h3>Runda {{ currentRound() }} / 3</h3>

      <!-- Boards for all players -->
      <div style="margin-bottom:16px">
        <h4>Tabele jucatori:</h4>
        @for (player of otherPlayers(); track player) {
          <p>
            <strong>{{ player }}:</strong>
            <span style="font-family:monospace;font-size:16px;letter-spacing:2px">
              ( {{ boards()[player] || '_ _ _ _ _ _ _ _ _' }} )
            </span>
          </p>
        }
        <p>
          <strong>{{ username }} (tu):</strong>
          <span style="font-family:monospace;font-size:16px;letter-spacing:2px">
            ( {{ boards()[username] || '_ _ _ _ _ _ _ _ _' }} )
          </span>
        </p>
      </div>

      <!-- Guess form -->
      @if (!guessedThisRound()) {
        <div style="border:1px solid #ccc;border-radius:8px;padding:16px">
          <h4>Ghiceste pozitia unui obiect:</h4>
          <label>Jucator tinta:
            <select [(ngModel)]="selectedTarget" style="margin:0 8px;padding:4px">
              @for (player of otherPlayers(); track player) {
                <option [value]="player">{{ player }}</option>
              }
            </select>
          </label>
          <label>Pozitia (1-9):
            <input type="number" [(ngModel)]="guessPosition" min="1" max="9" style="width:60px;margin:0 8px"/>
          </label>
          <button (click)="onSubmitGuess()"
                  style="padding:6px 16px;background:#388e3c;color:white;border:none;border-radius:4px;cursor:pointer">
            Trimite
          </button>
        </div>
      } @else {
        <p style="color:#888;font-style:italic">Propunere trimisa. Asteptam ceilalti jucatori...</p>
      }

      <!-- Round results (last round) -->
      @if (lastRoundGuesses().length > 0) {
        <div style="margin-top:16px;padding:12px;background:#f5f5f5;border-radius:8px">
          <h4>Rezultate runda {{ currentRound() - 1 }}:</h4>
          @for (g of lastRoundGuesses(); track g.guesser) {
            <p>
              <strong>{{ g.guesser }}</strong> → {{ g.target }} pozitia {{ g.position }}:
              <span [style.color]="g.mark === 'O' ? 'green' : g.mark === 'N' ? 'orange' : 'red'"
                    style="font-weight:bold">
                {{ g.mark }}
              </span>
              ({{ g.points }} puncte)
            </p>
          }
        </div>
      }
    }

    <!-- ═══ FINISHED: final scores ═══ -->
    @if (phase() === 'finished') {
      <h3>Joc terminat!</h3>

      <!-- Final boards -->
      <div style="margin-bottom:16px">
        <h4>Tabele finale:</h4>
        @for (player of allPlayers(); track player) {
          <p>
            <strong>{{ player }}:</strong>
            <span style="font-family:monospace;font-size:16px;letter-spacing:2px">
              ( {{ boards()[player] || '_ _ _ _ _ _ _ _ _' }} )
            </span>
          </p>
        }
      </div>

      <!-- Last round results -->
      @if (lastRoundGuesses().length > 0) {
        <div style="margin-bottom:16px;padding:12px;background:#f5f5f5;border-radius:8px">
          <h4>Rezultate ultima runda:</h4>
          @for (g of lastRoundGuesses(); track g.guesser) {
            <p>
              <strong>{{ g.guesser }}</strong> → {{ g.target }} pozitia {{ g.position }}:
              <span [style.color]="g.mark === 'O' ? 'green' : g.mark === 'N' ? 'orange' : 'red'"
                    style="font-weight:bold">
                {{ g.mark }}
              </span>
              ({{ g.points }} puncte)
            </p>
          }
        </div>
      }

      <!-- Scoreboard -->
      <h4>Clasament:</h4>
      <table style="border-collapse:collapse;width:300px">
        <tr style="background:#1976d2;color:white">
          <th style="padding:8px;text-align:left">#</th>
          <th style="padding:8px;text-align:left">Jucator</th>
          <th style="padding:8px;text-align:right">Puncte</th>
        </tr>
        @for (score of finalScores(); track score.username; let i = $index) {
          <tr style="border-bottom:1px solid #ddd">
            <td style="padding:8px">{{ i + 1 }}</td>
            <td style="padding:8px">{{ score.username }}</td>
            <td style="padding:8px;text-align:right;font-weight:bold">{{ score.totalPoints }}</td>
          </tr>
        }
      </table>
    }

    <p style="color:blue;font-style:italic;margin-top:12px">Waiting for updates...</p>
  `,
})
export class NewConfigComponent {
  api = inject(ApiService);
  ws = inject(WebSocketService);

  phase = signal<Phase>('setup');
  game = signal<GameDto | null>(null);
  boards = signal<{ [key: string]: string }>({});
  currentRound = signal(1);
  allPlayers = signal<string[]>([]);
  otherPlayers = signal<string[]>([]);
  guessedThisRound = signal(false);
  lastRoundGuesses = signal<GuessResultDto[]>([]);
  finalScores = signal<ScoreDto[]>([]);

  pos1 = 0; pos2 = 0; pos3 = 0;
  selectedTarget = '';
  guessPosition = 1;
  gameId = 0;

  statusMsg = signal('');
  errorMsg = signal('');
  username = localStorage.getItem('username') || '';

  constructor() {
    effect(() => {
      const event = this.ws.incomingEvent();
      if (!event) return;

      if (event.type === 'JOINED' && event.data) {
        const gameData = event.data as GameDto;
        this.game.set(gameData);
        this.gameId = gameData.gameId;
      }

      if (event.type === 'GAME_START' && event.data) {
        const startData = event.data as any;
        this.gameId = startData.gameId;
        this.allPlayers.set(startData.players);
        this.otherPlayers.set(startData.players.filter((p: string) => p !== this.username));
        this.selectedTarget = this.otherPlayers()[0] || '';
        this.boards.set(startData.boards);
        this.currentRound.set(startData.currentRound);
        this.guessedThisRound.set(false);
        this.phase.set('playing');
      }

      if (event.type === 'ROUND_RESULT' && event.data) {
        const result = event.data as RoundResultDto;
        this.boards.set(result.boards);
        this.lastRoundGuesses.set(result.guesses);
        this.currentRound.set(result.round + 1);
        this.guessedThisRound.set(false);
      }

      if (event.type === 'GAME_FINISHED' && event.data) {
        const result = event.data as RoundResultDto;
        this.boards.set(result.boards);
        this.lastRoundGuesses.set(result.guesses);
        this.finalScores.set(result.finalScores || []);
        this.phase.set('finished');
      }
    });
  }

  onSetPosition() {
    this.errorMsg.set('');
    const positions = [+this.pos1, +this.pos2, +this.pos3];

    for (const p of positions) {
      if (p < 1 || p > 9) {
        this.errorMsg.set('Toate pozitiile trebuie sa fie intre 1 si 9');
        return;
      }
    }
    if (new Set(positions).size !== 3) {
      this.errorMsg.set('Pozitiile trebuie sa fie diferite');
      return;
    }

    this.phase.set('waiting');
    this.statusMsg.set('');

    this.api.post<GameDto>('/positions', {
      username: this.username,
      positions
    }).subscribe({
      next: (result) => {
        this.game.set(result);
        this.gameId = result.gameId;
      },
      error: (err) => {
        this.errorMsg.set('Error: ' + (err.message || err));
        this.phase.set('setup');
      }
    });
  }

  onSubmitGuess() {
    this.errorMsg.set('');

    if (this.guessPosition < 1 || this.guessPosition > 9) {
      this.errorMsg.set('Pozitia trebuie sa fie intre 1 si 9');
      return;
    }
    if (!this.selectedTarget) {
      this.errorMsg.set('Selecteaza un jucator tinta');
      return;
    }

    const req: GuessRequest = {
      gameId: this.gameId,
      guesserUsername: this.username,
      targetUsername: this.selectedTarget,
      position: +this.guessPosition
    };

    this.api.post<void>('/guesses', req).subscribe({
      next: () => {
        this.guessedThisRound.set(true);
        this.statusMsg.set('Propunere trimisa!');
      },
      error: (err) => {
        this.errorMsg.set('Error: ' + (err.message || err));
      }
    });
  }
}
