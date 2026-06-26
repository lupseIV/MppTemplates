import {Component, effect, inject, OnDestroy, OnInit, signal} from '@angular/core';
import {ApiService} from '../../services/api.service';
import {WebSocketService} from '../../services/websocket.service';
import {
  CorrectGuessEvent,
  Event,
  GameOverEvent,
  GameStartPayload,
  GameStatusDto,
  NextTurnEvent,
  WordSubmit
} from '../../models/models';
import {GamePhase, GameStateComponent} from '../game-state/game-state.component';
import {KeyValuePipe} from '@angular/common';
import {FormsModule} from '@angular/forms';

@Component({
  selector: 'app-main',
  imports: [GameStateComponent, FormsModule, KeyValuePipe],
  template: `
    <h2>Ghiceste Cuvantul</h2>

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
        @if (!wordsReceived()) {
          <div>
            <input type="text" placeholder="Scrie cuvantul aici..." [(ngModel)]="wordInput" />
          </div>
          <button class="start-btn" (click)="onSubmitWord()" [disabled]="!wordInput.trim() || statusMsg() === 'Word Received'">
            Trimite cuvantul
          </button>
        } @else {
          <div class="words-display-list">
            @for (entry of myWords() | keyvalue; track entry.key) {
              <div class="player-word-row">
                <span class="player-name">{{ entry.key }}:</span>
                <span class="letter-token">{{ entry.value }}</span>
              </div>
            }
          </div>

          <div>
            <input type="text" placeholder="Scrie pentru cine ghicesti litera" [(ngModel)]="usernameGuess">
            <input type="text" placeholder="Scrie litera ghicita" [(ngModel)]="letterGuess">
            <button class="submit-btn" (click)="onSubmitGuess()" [disabled]="!usernameGuess().trim() || !letterGuess().trim() || hasPlayedThisRound()">
              Trimite ghicirea
            </button>
          </div>
        }

      </div>

      <div slot="finished">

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
    .letter-token { padding: 12px 20px; border: 2px solid #1976d2; border-radius: 6px; font-weight: bold; font-size: 1.4em; box-shadow: 2px 2px 5px rgba(0,0,0,0.1); }
    .words-display-list {
      display: flex;
      flex-direction: column;
      gap: 10px;
      margin-top: 12px;
    }
    .player-word-row {
      display: flex;
      align-items: center;
      gap: 12px;
    }
    .player-name {
      font-weight: bold;
      min-width: 100px;
    }
  `]
})
export class MainComponent implements OnInit, OnDestroy {
  api = inject(ApiService);
  ws = inject(WebSocketService);

  phase = signal<GamePhase>('not-started');
  statusMsg = signal<string>('');

  players = signal<string[]>([]);
  myWords =signal<Record<string, string>>({});
  winnerName = signal<string>('');
  scoresMap = signal<Map<string,number>>(new Map());

  currentUser = localStorage.getItem('username') || '';

  hasPlayedThisRound = signal<boolean>(false);

  wordInput = '';

  wordsReceived = signal<boolean>(false);

  usernameGuess = signal<string>('');
  letterGuess = signal<string>('');

  constructor() {
    effect(() => {
      const event = this.ws.incomingEvent();
      if (!event) return;
      console.log(event.type)

      if (event.type === 'GAME_START' && event.data) {
        const payload = event.data as GameStartPayload;

        if (payload.players) {
          this.players.set(payload.players);
          this.statusMsg.set('Partida a inceput! Alege un cuvant');
          this.hasPlayedThisRound.set(false);
          this.wordsReceived.set(false)
          this.scoresMap.set(new Map());
          this.wordInput = '';
          this.phase.set('playing')
        }
      }

      if (event.type === 'GAME_WORDS_REGISTERED' && event.data) {
        const payload = event.data as GameStartPayload;
        const words = { ...payload.words };
        console.log(words);
        if (words) {
          delete words[this.currentUser];
          this.players.set(payload.players);
          this.myWords.set(words);
          this.statusMsg.set('Toate cuvintele primite');
          this.hasPlayedThisRound.set(false);
          this.wordsReceived.set(true)
          this.scoresMap.set(new Map());
          this.wordInput = '';
          this.phase.set('playing')
        }
      }

      if (event.type === 'GAME_CORRECT_GUESS' && event.data){
         const payload = event.data as CorrectGuessEvent;
         console.log(payload)
        if(payload.guessed != this.currentUser) {
          this.myWords.update(currentWords => {
            return {
              ...currentWords,
              [payload.guessed]: payload.word
            };
          });
        }
        if (payload.scores) {
          this.scoresMap.set(new Map(Object.entries(payload.scores)));
        }
        this.statusMsg.set('Litera ghicita');
      }

      if (event.type === 'GAME_OVER' && event.data) {
        const payload = event.data as GameOverEvent;
        this.winnerName.set(payload.winner);
        if (payload.scores) {
          this.scoresMap.set(new Map(Object.entries(payload.scores)));
        }
        this.phase.set('finished');
        this.statusMsg.set('Jocul s-a terminat!');
      }

      if (event.type === 'NEW_ROUND_EVENT'){
        console.log(event.type)
        this.statusMsg.set('Runda noua');
        this.hasPlayedThisRound.set(false);
      }

      if(event.type === 'NEXT_TURN_EVENT'){
        console.log(event.type)
        const payload = event.data as NextTurnEvent;
        if(payload.username === this.currentUser){
          this.statusMsg.set('Este randul tau sa ghicesti');
          this.hasPlayedThisRound.set(false);
        } else {
          this.statusMsg.set(`Este randul lui ${payload.username} sa ghiceasca`);
          this.hasPlayedThisRound.set(true);
        }
      }
    });
  }

  ngOnInit() {
    this.api.get<GameStatusDto>('/game/status').subscribe({
      next: (gameState) => {
        if (gameState.status === 'PLAYING' && gameState.activePlayers.includes(this.currentUser)) {
          this.phase.set('playing');
          this.players.set(gameState.activePlayers);
          this.statusMsg.set('Partida a inceput! Alege un cuvant');

        } else if (gameState.status === 'PLAYING') {
          this.phase.set('waiting');
          this.statusMsg.set('Jocul a inceput deja. Vei intra runda urmatoare.');
          this.players.set(gameState.activePlayers);
        } else if (gameState.status === 'FINISHED') {
          this.phase.set('finished');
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
      error: (err) => {
        this.statusMsg.set('Eroare la pornire: ' + (err.error?.detail || 'Server inaccesibil'));
      }
    });
  }

  onSubmitWord() {
    const word = this.wordInput.trim().toUpperCase();
    if (!word || this.hasPlayedThisRound()) return;

    this.api.post<WordSubmit>('/game/words', {
      username: this.currentUser,
      word: word
    }).subscribe({
      next : (res: WordSubmit) => {
        this.statusMsg.set(res.message);
      },
      error: (err) => {
        this.hasPlayedThisRound.set(false);
        this.statusMsg.set(err.error?.detail || 'Eroare la trimiterea cuvantului.');
      }
    });
  }

  onSubmitGuess(){
    const payload = {
      username: this.currentUser,
      guessingFor: this.usernameGuess(),
      letterGuess: this.letterGuess(),
    }
    this.hasPlayedThisRound.set(true);
    this.api.put('/game/guess', payload).subscribe({
      next: (res) => {
        this.statusMsg.set('Ghicirea a fost trimisa!');
        this.usernameGuess.set('');
        this.letterGuess.set('');
      },
      error: (err) => {
        this.hasPlayedThisRound.set(false);
        this.statusMsg.set(err.error?.detail || 'Eroare la trimiterea ghicirii.');
      }
    });

  }

  onResetGame() {

  }

  ngOnDestroy() {
    this.ws.disconnect();
  }
}
