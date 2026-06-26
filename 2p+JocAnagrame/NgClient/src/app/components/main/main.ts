import {Component, effect, inject, OnDestroy, OnInit, signal} from '@angular/core';
import {ApiService} from '../../services/api.service';
import {WebSocketService} from '../../services/websocket.service';
import {Event, GameStartPayload, GameStatusDto, RoundResultPayload} from '../../models/models';
import {GamePhase, GameStateComponent} from '../game-state/game-state.component';
import {KeyValuePipe} from '@angular/common';
import {FormsModule} from '@angular/forms';

@Component({
  selector: 'app-main',
  imports: [GameStateComponent, FormsModule, KeyValuePipe],
  template: `
    <h2>Joc Anagrame</h2>

    @if (api.error()) { <p style="color:red">{{ api.error() }}</p> }

    <app-game-state
      [phase]="phase()"
      [statusMsg]="statusMsg()"
      [players]="players()"
      [scores]="scoresMap()"
      [winner]="winnerName()"
      (playAgain)="onResetGame()"
    >

      <div slot="setup">
        <button class="start-btn" (click)="onStartGame()">
          Start Game
        </button>
      </div>

      <div slot="playing">

        <!-- Rezultat runda precedenta -->
        @if (lastRoundResult()) {
          <div style="background: #f5f5f5; padding: 12px; border-radius: 6px; margin-bottom: 15px;">
            <h4>Rezultat runda {{ lastRoundResult()!.roundNumber }}:</h4>
            <p><strong>Cuvantul corect:</strong> <span style="color: #2e7d32; font-size: 1.3em;">{{ lastRoundResult()!.targetWord }}</span></p>
            <ul>
              @for (entry of lastRoundResult()!.roundChoices | keyvalue; track entry.key) {
                <li>
                  <strong>{{ entry.key }}:</strong> a ghicit "{{ entry.value }}"
                  - <span style="color: #1565c0;">{{ lastRoundResult()!.roundScores[entry.key] }} puncte</span>
                </li>
              }
            </ul>
          </div>
        }

        <h3>Runda curenta - Literele tale:</h3>
        <div class="letters-container">
          @for (letter of myletters(); track $index) {
            <span class="letter-token">{{ letter }}</span>
          }
        </div>

        <p class="muted">Formeaza un cuvant din literele de mai sus:</p>

        <div style="display: flex; gap: 10px; align-items: center; margin: 10px 0;">
          <input
            [(ngModel)]="wordInput"
            name="word"
            placeholder="Scrie cuvantul aici..."
            [disabled]="hasPlayedThisRound()"
            style="padding: 10px; font-size: 1.1em; border: 2px solid #1976d2; border-radius: 4px; width: 200px; text-transform: uppercase;"
            (keyup.enter)="onSubmitWord()"
          />
          <button
            class="submit-btn"
            [disabled]="hasPlayedThisRound() || !wordInput.trim()"
            (click)="onSubmitWord()">
            Trimite
          </button>
        </div>

        @if (hasPlayedThisRound()) {
          <p style="color: #e65100; font-style: italic;">Ai trimis cuvantul! Se asteapta ca si ceilalti jucatori sa aleaga...</p>
        }

      </div>

      <div slot="finished">
        @if (lastRoundResult()) {
          <div style="background: #f5f5f5; padding: 12px; border-radius: 6px; margin-bottom: 15px;">
            <h4>Ultima runda ({{ lastRoundResult()!.roundNumber }}):</h4>
            <p><strong>Cuvantul corect:</strong> {{ lastRoundResult()!.targetWord }}</p>
            <ul>
              @for (entry of lastRoundResult()!.roundChoices | keyvalue; track entry.key) {
                <li>
                  <strong>{{ entry.key }}:</strong> "{{ entry.value }}"
                  - {{ lastRoundResult()!.roundScores[entry.key] }} puncte
                </li>
              }
            </ul>
          </div>
        }
      </div>

    </app-game-state>
  `,
  styles: [`
    .start-btn { padding: 10px 20px; background: #2e7d32; color: white; border: none; border-radius: 4px; cursor: pointer; font-size: 1.1em; }
    .start-btn:hover { background: #1b5e20; }
    .submit-btn { padding: 10px 20px; background: #1976d2; color: white; border: none; border-radius: 4px; cursor: pointer; font-size: 1.1em; }
    .submit-btn:hover:not(:disabled) { background: #1565c0; }
    .submit-btn:disabled { opacity: 0.5; cursor: not-allowed; }
    .letters-container { display: flex; gap: 10px; margin: 15px 0; }
    .letter-token { padding: 12px 20px; background: #fff; border: 2px solid #1976d2; border-radius: 6px; font-weight: bold; font-size: 1.4em; box-shadow: 2px 2px 5px rgba(0,0,0,0.1); }
  `]
})
export class MainComponent implements OnInit, OnDestroy {
  api = inject(ApiService);
  ws = inject(WebSocketService);

  phase = signal<GamePhase>('not-started');
  statusMsg = signal<string>('');

  players = signal<string[]>([]);
  myletters = signal<string[]>([]);
  winnerName = signal<string>('');
  scoresMap = signal<Map<string,number>>(new Map());

  currentUser = localStorage.getItem('username') || '';

  hasPlayedThisRound = signal<boolean>(false);
  lastRoundResult = signal<RoundResultPayload | null>(null);

  wordInput = '';

  constructor() {
    effect(() => {
      const event = this.ws.incomingEvent();
      if (!event) return;

      if (event.type === 'GAME_START' && event.data) {
        const payload = event.data as GameStartPayload;
        const myLetters = payload.playerLetters[this.currentUser];

        if (myLetters) {
          this.phase.set('playing');
          this.players.set(payload.players);
          this.myletters.set(myLetters);
          this.statusMsg.set('Partida a inceput! Formeaza un cuvant din litere!');
          this.lastRoundResult.set(null);
          this.hasPlayedThisRound.set(false);
          this.scoresMap.set(new Map());
          this.wordInput = '';
        } else if (!payload.players.includes(this.currentUser)) {
          this.phase.set('waiting');
          this.statusMsg.set('Un joc este deja in desfasurare. Esti in starea de asteptare...');
        }
      }

      if (event.type === 'ROUND_COMPLETE' && event.data) {
        const result = event.data as RoundResultPayload;

        this.lastRoundResult.set(result);
        this.hasPlayedThisRound.set(false);
        this.wordInput = '';

        // Actualizam scorurile totale
        this.scoresMap.set(new Map(Object.entries(result.totalScores)));

        if (result.isGameOver) {
          this.phase.set('finished');
          this.winnerName.set(result.finalWinner || 'Remiza');
          this.statusMsg.set('Jocul s-a terminat!');
        } else {
          // Preluam literele noi pentru runda urmatoare
          if (result.newLetters && result.newLetters[this.currentUser]) {
            this.myletters.set(result.newLetters[this.currentUser]);
          }
          this.statusMsg.set('Runda noua! Formeaza un cuvant din noile litere.');
        }
      }

      if (event.type === 'UPDATED') {
        // Reset game event
        this.phase.set('not-started');
        this.myletters.set([]);
        this.players.set([]);
        this.lastRoundResult.set(null);
        this.scoresMap.set(new Map());
        this.wordInput = '';
      }
    });
  }

  ngOnInit() {
    this.api.get<GameStatusDto>('/game/status').subscribe({
      next: (gameState) => {
        if (gameState.status === 'PLAYING') {
          this.phase.set('waiting');
          this.statusMsg.set('Jocul a inceput deja. Vei intra runda urmatoare.');
          this.players.set(gameState.activePlayers);
        } else if (gameState.status === 'FINISHED') {
          this.phase.set('finished');
          this.winnerName.set(gameState.winner || '');
        } else {
          this.phase.set('not-started');
        }
      },
      error: () => {
        this.phase.set('not-started');
      }
    });
  }

  onStartGame() {
    this.api.post('/game/start', { username: this.currentUser }).subscribe({
      next: () => {
        this.statusMsg.set('Se initializeaza partida...');
      },
      error: (err) => {
        this.statusMsg.set('Eroare la pornire: ' + (err.error?.detail || 'Server inaccesibil'));
      }
    });
  }

  onResetGame() {
    this.api.post('/game/reset', {}).subscribe(() => {
      this.phase.set('not-started');
      this.myletters.set([]);
      this.players.set([]);
      this.statusMsg.set('Jocul a fost resetat.');
      this.lastRoundResult.set(null);
      this.wordInput = '';
    });
  }

  onSubmitWord() {
    const word = this.wordInput.trim().toUpperCase();
    if (!word || this.hasPlayedThisRound()) return;

    this.hasPlayedThisRound.set(true);
    this.api.post('/game/play-word', {
      username: this.currentUser,
      guessedWord: word
    }).subscribe({
      error: (err) => {
        this.hasPlayedThisRound.set(false);
        this.statusMsg.set(err.error?.detail || 'Eroare la trimiterea cuvantului.');
      }
    });
  }

  ngOnDestroy() {
    this.ws.disconnect();
  }
}
