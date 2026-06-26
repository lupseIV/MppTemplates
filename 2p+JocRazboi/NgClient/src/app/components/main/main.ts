import {Component, effect, inject, OnDestroy, OnInit, signal} from '@angular/core';
import {ApiService} from '../../services/api.service';
import {WebSocketService} from '../../services/websocket.service';
import {Event, GameStartPayload, GameStatusDto, RoundResultPayload} from '../../models/models';
import {GamePhase, GameStateComponent} from '../game-state/game-state.component';
import {FormsModule} from '@angular/forms';
import {KeyValuePipe} from '@angular/common';

/**
 * ══════════════════════════════════════════════════════════════════
 * BOILERPLATE MAIN COMPONENT — copy, rename, adapt for your exam.
 *
 * Shows:
 *   1. Loading data via REST on init
 *   2. Handling WebSocket events via effect() + signal
 *   3. POST mutation that triggers a server broadcast
 * ══════════════════════════════════════════════════════════════════
 *
 * Replace:
 *   - items / ItemDto with your actual entity
 *   - API paths with your endpoints
 *   - Template with your exam UI
 */

// TODO: replace with your actual DTO
interface ItemDto {
  id: number;
  name: string;
}

@Component({
  selector: 'app-main',
  imports: [GameStateComponent, FormsModule, KeyValuePipe],
  template: `
    <h2>Cards Game</h2>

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
        @if (lastRoundChoices()) {
          <div style="background: #f5f5f5; padding: 12px; border-radius: 6px; margin-bottom: 15px;">
            <h4>Rezultat rundă precedentă:</h4>
            <ul>
              @for (entry of lastRoundChoices() | keyvalue; track entry.key) {
                <li><strong>{{ entry.key }}:</strong> a jucat cartea {{ entry.value }}</li>
              }
            </ul>
            <p style="font-weight: bold; color: #1565c0;">
              @if (lastRoundWinner() === 'DRAW') {
                Rundă egală! Nimeni nu a câștigat cărțile.
              } @else {
                Câștigător rundă: {{ lastRoundWinner() }}!
              }
            </p>
          </div>
        }

        <h3>Cărțile tale disponibile:</h3>
        <p class="muted">Alege o carte (apasă pe ea). După ce ai ales, nu o mai poți schimba până nu termină toți ceilalți.</p>

        <div class="cards-container">
          @for (card of myCards(); track card) {
            <button
              class="card-btn"
              [disabled]="hasPlayedThisRound()"
              (click)="onSelectCard(card)">
              {{ card }}
            </button>
          }
        </div>

        @if (hasPlayedThisRound()) {
          <p style="color: #e65100; font-style: italic;">Ai trimis cartea! Se așteaptă ca și ceilalți jucători să aleagă...</p>
        }

      </div>

      <div slot="finished">
        <p class="muted">Așteaptă ca administratorul sau jucătorii să restarteze meciul.</p>
      </div>

    </app-game-state>
  `,
  styles: [`
    .start-btn { padding: 10px 20px; background: #2e7d32; color: white; border: none; border-radius: 4px; cursor: pointer; font-size: 1.1em; }
    .start-btn:hover { background: #1b5e20; }
    .cards-container { display: flex; gap: 10px; margin: 15px 0; }
    .card-token { padding: 12px 20px; background: #fff; border: 2px solid #1976d2; border-radius: 6px; font-weight: bold; font-size: 1.2em; box-shadow: 2px 2px 5px rgba(0,0,0,0.1); }
    .players-list { font-weight: bold; color: #333; }
  `]
})
export class MainComponent implements OnInit, OnDestroy {
  api = inject(ApiService);
  ws = inject(WebSocketService);

  phase = signal<GamePhase>('not-started');
  statusMsg = signal<string>('');

  players = signal<string[]>([]);
  myCards = signal<string[]>([]);
  winnerName = signal<string>('');
  scoresMap = signal<Map<string,number>>(new Map());

  currentUser = localStorage.getItem('username') || '';

  hasPlayedThisRound = signal<boolean>(false);
  lastRoundChoices = signal<Record<string, string> | null>(null);
  lastRoundWinner = signal<string>('');

  constructor() {
    // ── Reactive event handler ──────────────────────────────────────────
    // Runs every time ws.incomingEvent() changes (i.e. a new broadcast arrives)
    effect(() => {
      const event = this.ws.incomingEvent();
      if (!event) return;

      if (event.type === 'GAME_START' && event.data) {
        const payload = event.data as GameStartPayload;
        const myCards = payload.playerCards[this.currentUser];

        if (myCards) {
          // Utilizatorul curent face parte din joc
          this.phase.set('playing');
          this.players.set(payload.players);
          this.myCards.set(myCards);
          this.statusMsg.set('Partida a început! Mult succes!');
          this.lastRoundChoices.set(null);
          this.lastRoundWinner.set('');
          this.hasPlayedThisRound.set(false);
          this.scoresMap.set(new Map());
        } else {
          // S-a logat târziu și jocul a pornit fără el conform cerinței:
          this.phase.set('waiting');
          this.statusMsg.set('Un joc este deja în desfășurare. Ești în starea de așteptare...');
        }
      }

      if (event.type === 'ROUND_COMPLETE' && event.data) {
        const result = event.data as RoundResultPayload;

        this.lastRoundChoices.set(result.roundChoices);
        this.lastRoundWinner.set(result.roundWinner);
        this.hasPlayedThisRound.set(false); // Deblocăm utilizatorul pentru runda următoare
        this.statusMsg.set('');
        // Actualizăm cărțile rămase (eliminăm cartea pe care tocmai am jucat-o noi)


        // Mapăm scorurile din Record în Map-ul cerut de <app-game-state>
        this.scoresMap.set(new Map(Object.entries(result.currentScores)));
        if (result.isGameOver) {
          // Schimbăm faza în 'finished' pentru ca app-game-state să comute ecranul!
          this.phase.set('finished');

          // Preluăm câștigătorul final stabilit de server (pe baza scorului total)
          this.winnerName.set(result.finalWinner || 'Remiză');
          this.statusMsg.set('Jocul s-a terminat cu succes!');
          this.hasPlayedThisRound.set(false);
        } else {
          const myPlayedCard = result.roundChoices[this.currentUser];
          if (myPlayedCard) {
            this.myCards.update(cards => cards.filter(c => c !== myPlayedCard)); //
          }
          this.hasPlayedThisRound.set(false);
          this.statusMsg.set('');
        }
      }

      if (event.type === 'GAME_OVER' && event.data) {
        const payload = event.data as GameStatusDto;
        this.phase.set('finished');
        this.winnerName.set(payload.winner || 'Remiză');

        if (payload.scores) {
          this.scoresMap.set(new Map(Object.entries(payload.scores)));
        }
      }
    });
  }

  ngOnInit() {
    this.api.get<GameStatusDto>('/game/status').subscribe({
      next: (gameState) => {
        if (gameState.status === 'PLAYING') {
          // Joc în desfășurare -> Îl trimitem direct în faza de așteptare (Waiting) conform imaginii
          this.phase.set('waiting');
          this.statusMsg.set('Jocul a început deja. Vei intra runda următoare.');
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
        // Nu mutăm faza direct aici! Așteptăm confirmarea globală prin WebSocket
        this.statusMsg.set('Se inițializează partida...');
      },
      error: (err) => {
        this.statusMsg.set('Eroare la pornire: ' + (err.error?.detail || 'Server inaccesibil'));
      }
    });
  }
  onResetGame() {
    this.api.post('/game/reset', {}).subscribe(() => {
      this.phase.set('not-started');
      this.myCards.set([]);
      this.players.set([]);
      this.statusMsg.set('Jocul a fost resetat. Configurați o nouă rundă.');
    });
  }
  onSelectCard(card: string) {
    if (this.hasPlayedThisRound()) return; // Prevenim trimiterile multiple

    this.hasPlayedThisRound.set(true); // Îl blocăm vizual
    this.api.post('/game/play-card', {
      username: this.currentUser,
      card: card
    }).subscribe({
      error: (err) => {
        this.hasPlayedThisRound.set(false);
        this.statusMsg.set(err.error?.detail || 'Eroare la trimiterea cărții.');
      }
    });
  }
  ngOnDestroy() {
    this.ws.disconnect();
  }
}
