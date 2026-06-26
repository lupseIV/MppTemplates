import {Component, computed, effect, inject, OnDestroy, OnInit, signal} from '@angular/core';
import { ApiService } from '../../services/api.service';
import { GameService } from '../../services/game.service';
import { WebSocketService } from '../../services/websocket.service';
import { EventType, ServerEvent } from '../../models';
import {FormsModule} from '@angular/forms'; // Imported from your models barrel

@Component({
  selector: 'app-main',
  template: `
    <h2>Game Dashboard</h2>

    @if (api.error()) {
      <p style="color:red; font-weight:bold;">⚠️ Error: {{ api.error() }}</p>
    }

    @if (!gameService.gameId()) {
      <div class="lobby-init">
        <h3>Welcome, {{ api.username() }}</h3>

        <p>Set your age below to search for or establish an open match room:</p>
        <input type="number" [(ngModel)]="playerAge" placeholder="Enter your Age"
               style="margin-right: 8px; padding: 4px;"/>
        <button [disabled]="api.loading() || playerAge <= 0" (click)="onJoinLobby()">
          Join / Search Match Lobby
        </button>


      </div>
    } @else if (!gameService.activeTurnPlayer() && !gameService.isGameFinished()) {
      <div class="lobby-waiting">
        <h3>Waiting in Room ID: #{{ gameService.gameId() }}</h3>
        <p>Connected Players ({{ gameService.playersInLobby().length }} / {{ gameService.totalRounds() }}):</p>
        <ul>
          @for (player of gameService.playersInLobby(); track player) {
            <li>👤 {{ player }} @if (player === api.username()) {
              <strong>(You)</strong>
            }</li>
          }
        </ul>
        <div class="spinner">⏳ Waiting for additional peers to join...</div>
      </div>
    }

    @if (gameService.gameId() && gameService.activeTurnPlayer() &&
    !gameService.activeConfigValue() && !gameService.isGameFinished()) {
      <div class="config-phase" style="border: 1px solid #ccc; padding: 15px; margin: 15px 0;">
        <h3>🛠️ Game Matrix Configuration Setup</h3>

        @if (gameService.isMyTurn()) {
          <p style="color: green; font-weight: bold;">🌟 You are the designated configuration picker! Select a system
            layout:</p>
          <div class="config-actions" style="display: flex; gap: 10px; flex-wrap: wrap;"> //
            @for (item of gameService.displayedConfigs(); track item.id) {
              <button class="config-matrix-tile"
                      [disabled]="!gameService.isMyTurn()"
                    (click)="onSelectConfig(item.categoryOrType)"
                      style="padding: 8px 12px;">
                🎮 {{ item.categoryOrType }}
                @if (item.points > 0) { (Base Points: {{ item.points }}) }
              </button>
            } @empty {
              <p style="color: red;">No template items received from backend engine.</p>
            }
          </div>
        } @else {
          <p>⏳ Player <strong>{{ gameService.activeTurnPlayer() }}</strong> is currently choosing the active grid
            structure...</p>
        }
      </div>
    }

    @if (gameService.gameId() && gameService.activeConfigValue() && !gameService.isGameFinished()) {
      <div class="gameplay-area">
        <div class="game-meta" style="background: #f4f4f4; padding: 10px; margin-bottom: 15px;">
          <p><strong>Round Context Matrix:</strong> {{ gameService.activeConfigValue() }}</p>
          <p><strong>Current Turn:</strong>
            @if (gameService.isMyTurn()) {
              <span style="color: green; font-weight: bold;"> YOUR TURN!</span>
            } @else {
              <span>⏳ Waiting for {{ gameService.activeTurnPlayer() }}...</span>
            }
          </p>
        </div>

        <div class="matrix-board-wrapper">
          <h3>🗺️ Active Gameplay Target Grid</h3>

          <div class="matrix-grid-board">
            @for (rowArray of gridMatrix(); track rowIndex; let rowIndex = $index) {
              <div class="matrix-row">

                @for (cellValue of rowArray; track colIndex; let colIndex = $index) {
                  <button
                    class="matrix-cell-btn"
                    [disabled]="!gameService.isMyTurn() || api.loading()"
                    (click)="onMove(rowIndex + ',' + colIndex)">

                    <span class="cell-points">{{ cellValue }} pts</span>
                    <span class="cell-coords">[{{ rowIndex }},{{ colIndex }}]</span>

                  </button>
                }

              </div>
            } @empty {
              <div class="alert alert-info">⏳ Initializing matrix cell maps...</div>
            }
          </div>
        </div>

        <div class="text-turn-wrapper" style="background: #f8fafc; padding: 16px; border-radius: 8px; border: 1px solid #e2e8f0; max-width: 400px;">
          <h3>🔤 Active Round Turn</h3>
          <p><strong>Active Requirement Target:</strong> {{ gameService.activeConfigValue() }}</p>

          <div class="input-group" style="display: flex; flex-direction: column; gap: 8px; margin-top: 12px;">
            <label for="wordInput" style="font-weight: 600; font-size: 14px; color: #475569;">Your Submission:</label>

            <input
              #playerInput
              id="wordInput"
              type="text"
              placeholder="Type your answer here..."
              [disabled]="!gameService.isMyTurn() || api.loading()"
              (keyup.enter)="gameService.isMyTurn() && !api.loading() && onMove(playerInput.value); playerInput.value=''"
              style="padding: 10px; border: 2px solid #cbd5e1; border-radius: 6px; font-size: 14px;" />

            <button
              [disabled]="!gameService.isMyTurn() || api.loading() || !playerInput.value.trim()"
              (click)="onMove(playerInput.value); playerInput.value=''"
              style="padding: 10px; background-color: #2563eb; color: white; border: none; border-radius: 6px; font-weight: bold; cursor: pointer;">
               Submit Answer Choice
            </button>
          </div>
        </div>

        @if (gameService.roundScoresLog().length > 0) {
          <div class="scoreboard-snapshot" style="margin-top: 20px; border-top: 2px dashed #bbb; padding-top: 10px;">
            <h4>📋 Prior Turn Evaluation Matrix Breakdown:</h4>
            <table border="1" cellpadding="5" style="border-collapse: collapse; width: 100%;">
              <thead>
              <tr style="background: #eee;">
                <th>Player Username</th>
                <th>Submitted Target Coordinate</th>
                <th>Points Accumulated</th>
              </tr>
              </thead>
              <tbody>
                @for (score of gameService.roundScoresLog(); track score.username) {
                  <tr>
                    <td>{{ score.username }}</td>
                    <td><code>{{ score.submission }}</code></td>
                    <td><strong>+{{ score.pointsEarned }}</strong></td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </div>
    }

    @if (gameService.isGameFinished(); as winnerDetails) {
      <div class="game-over-podium"
           style="background: #eef9ee; border: 2px solid green; padding: 20px; text-align: center; margin-top: 20px;">
        <h2>🏆 Match Concluded! 🏆</h2>
        <h3>Absolute Game Winner: <span style="color: darkgreen;">{{ gameService.finalWinnerDetails()?.winner }}</span>
        </h3>
        <p>Total Winning Score Points: <strong>{{ gameService.finalWinnerDetails()?.winnerPoints }} pts</strong></p>

        <button (click)="onResetLobbySession()" style="margin-top: 15px; padding: 8px 16px;">
          🔄 Back to Lobby Main Menu
        </button>
      </div>
    }
  `,
  imports: [
    FormsModule
  ],
  styleUrls: ['./main.component.css']
})
export class MainComponent implements OnInit, OnDestroy {
  // ── Inject decoupled service architectures ───────────────────────────
  protected readonly api = inject(ApiService);
  protected readonly gameService = inject(GameService);
  private readonly ws = inject(WebSocketService);

  // Component local model input fields
  protected playerAge: number = 20;
  private localPlayerId: number = 0;

  protected readonly gridMatrix = computed(() => {
    const rawConfig = this.gameService.activeConfigValue();
    if (!rawConfig) return [];

    // Split rows by the pipe character '|'
    return rawConfig.split('|').map(row => {
      // Split each column cell value by commas ','
      return row.split(',');
    });
  });

  constructor() {
    // ── Single Reactive Broadcast Event Handler Effect ───────────────────
    effect(() => {
      const inboundEvent = this.ws.incomingEvent() as ServerEvent<any> | null;
      if (!inboundEvent) return;

      // Map safe string structures to explicit domain EventType enums
      const mappedEvent: ServerEvent<any> = {
        type: inboundEvent.type as EventType,
        id: inboundEvent.id,
        data: inboundEvent.data
      };

      // Forward the updates straight into the GameService state engine
      this.gameService.handleIncomingWebSocketEvent(mappedEvent);
    });
  }

  ngOnInit() {
    // Verify user is actively loaded, fallback to root if lost
    if (!this.api.username()) {
      this.onResetLobbySession();
    }
  }

  ngOnDestroy() {
    // Gracefully decouple socket connectivity chains on navigate-away
    this.ws.disconnect();
  }

  // ══════════════════════════════════════════════════════════════════════
  // ACTIONS — REST HTTP PIPELINE INVOKERS
  // ══════════════════════════════════════════════════════════════════════

  onJoinLobby(): void {
    const currentUsername = this.api.username();
    if (!currentUsername) return;

    this.gameService.joinLobby(currentUsername, this.playerAge).subscribe({
      next: (gameSnapshot) => {
        // Find our local player instance object to register our sequential playerId
        const me = gameSnapshot.players.find(p => p.username === currentUsername);
        if (me) {
          this.localPlayerId = me.id;
          localStorage.setItem('playerId', String(me.id));
        }
      }
    });
  }

  onSelectConfig(chosenLayoutString: string): void {
    const activeGameId = this.gameService.gameId();
    if (!activeGameId) return;

    // Send choice cleanly via HTTP POST
    this.gameService.chooseConfiguration(activeGameId, chosenLayoutString).subscribe();
  }

  onMove(coordinatePayload: string): void {
    const activeGameId = this.gameService.gameId();
    if (!activeGameId) return;

    // Submit user move choice via clean REST HTTP POST
    this.gameService.submitMove(
      activeGameId,
      this.localPlayerId,
      coordinatePayload,
      this.gameService.currentRoundNumber()
    ).subscribe();
  }

  onResetLobbySession(): void {
    this.gameService.resetLobbySession();
  }
}
