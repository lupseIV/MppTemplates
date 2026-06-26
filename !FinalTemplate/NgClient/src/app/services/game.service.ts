import { Injectable, inject, signal, computed } from '@angular/core';
import { ApiService } from './api.service';
import { Observable } from 'rxjs';
import { tap } from 'rxjs/operators';

// --- Import your structured TypeScript DTO layers ---
import {
  Game,
  Round,
  ServerEvent,
  EventType,
  RoundEndDto,
  GameFinish,
  MoveSubmissionDto, PlayerScoreSnapshot, JoinRequestDto, ConfigSelectionDto, ConfigAdditionDto, AllPlayersJoinedDto,
  Generated, ConfigItem, AllConfigsPicked
} from '../models';
import {RoundHistoryDto} from '../components/rest1/history-view';
@Injectable({ providedIn: 'root' })
export class GameService {
  private readonly api = inject(ApiService);

  // ═════════════════════════════════════════════════════════════════════════
  // ⚡ REACTIVE SIGNALS STATE ENGINE
  // ═════════════════════════════════════════════════════════════════════════
  readonly gameId = signal<number | null>(null);
  readonly totalRounds = signal<number>(0);
  readonly currentRoundNumber = signal<number>(1);
  readonly activeTurnPlayer = signal<string | null>(null);
  readonly activeConfigValue = signal<string | null>(null);
  readonly playersInLobby = signal<string[]>([]);
  readonly displayedConfigs = signal<ConfigItem[]>([]); //

  // Historical trail logs for Requirement 5 & Turn snapshots
  readonly roundScoresLog = signal<PlayerScoreSnapshot[]>([]);
  readonly finalWinnerDetails = signal<GameFinish | null>(null);

  // ── Computed Helpers ──────────────────────────────────────────────────
  readonly isMyTurn = computed(() => {
    const currentMe = this.api.username();
    return currentMe ? this.activeTurnPlayer() === currentMe : false;
  });

  readonly isGameFinished = computed(() => this.finalWinnerDetails() !== null);

  // ═════════════════════════════════════════════════════════════════════════
  // 📥 HTTP REST TRANSACTION METHODS (Client Actions Pipeline)
  // ═════════════════════════════════════════════════════════════════════════

  /**
   * 1. Join or create an open waiting room lobby space
   * Triggered inside your Component's onInit lifecycle hook
   */
  joinLobby(username: string, age: number): Observable<Game> {
    const payload: JoinRequestDto = { username, age };
    return this.api.post<Game>('/games/lobby', payload).pipe(
      tap((game: Game) => {
        this.gameId.set(game.id);
        this.totalRounds.set(game.totalRounds);
        this.playersInLobby.set(game.players.map(p => p.username));
        if (game.activeConfigValue) {
          this.activeConfigValue.set(game.activeConfigValue);
        }
      })
    );
  }

  /**
   * 2. Lock in a chosen configuration layout (Requirement 2/3 variants)
   */
  chooseConfiguration(gameId: number, selectedConfigValue: string): Observable<string> {
    const payload: ConfigSelectionDto = { gameId, selectedConfigValue };
    // return this.api.post<string>('/game/config', payload).pipe(
    //   tap(() => this.activeConfigValue.set(selectedConfigValue))
    // );
    return this.api.post<string>(`/games/${gameId}/configuration`, payload);
  }

  /**
   * 3. Submit a game round move turn choice securely
   */
  submitMove(gameId: number, playerId: number, movePayload: string, currentRoundNum: number): Observable<string> {
    const payload: MoveSubmissionDto = { gameId, playerId, movePayload, currentRoundNum };
    return this.api.post<string>(`/games/${gameId}/rounds/${currentRoundNum}/moves`, payload);
  }

  /**
   * 4. REST 1 (Requirement 5): Query past game turn timelines filtered by criteria
   */
  getFilteredHistory(gameId: number, totalRounds: number): Observable<RoundHistoryDto[]> {
    return this.api.get<RoundHistoryDto[]>(`/games/${gameId}/history?totalRounds=${totalRounds}`);
  }

  /**
   * 5. REST 2 (Requirement 6): Independent configuration dictionary asset uploads
   */
  addIndependentConfig(categoryOrType: string, contentValue: string, points: number): Observable<any> {
    const payload: ConfigAdditionDto = { categoryOrType, contentValue, points };
    return this.api.post<any>('/configs', payload);
  }

  // ═════════════════════════════════════════════════════════════════════════
  // 📢 DOWNSTREAM WEBSOCKET BROADCAST RECEIVER HUB
  // ═════════════════════════════════════════════════════════════════════════
  /**
   * Central processor mapping asynchronous STOMP topic events safely into Signals
   */
  public handleIncomingWebSocketEvent(event: ServerEvent<any>): void {
    switch (event.type) {

      case EventType.ALL_PLAYERS_JOINED:
        const joinedData = event.data as AllPlayersJoinedDto;
        this.activeTurnPlayer.set(joinedData.configPicker); // Identifies who acts first
        this.currentRoundNumber.set(1);
        if (joinedData.configItems) {
          this.displayedConfigs.set(joinedData.configItems);
        }
        break;

      case EventType.ALL_CONFIGS_PICKED:
        // Handled if configuration data choices are directly pushed
        const pickedData = event.data as AllConfigsPicked;

        // Check that the server actually sent down the configured item template details
        if (pickedData.configs && pickedData.configs.length > 0) {
          const activeConfigItem = pickedData.configs[0]; // Fetch the chosen item entity

          // Save the raw rule string (e.g., the dense matrix "10,0,20|0,50,0") straight to your game layout tracker
          this.activeConfigValue.set(activeConfigItem.contentValue);
        }
        break;

      case EventType.GENERATED:
        const moveData = event.data as Generated;
        if (moveData.nextTurnUsername) {
          this.activeTurnPlayer.set(moveData.nextTurnUsername);
        }
        if (moveData.roundNumber > this.currentRoundNumber()) {
          this.currentRoundNumber.set(moveData.roundNumber);
        }
        break;

      case EventType.ROUND_END:
        const roundEndData = event.data as RoundEndDto;
        this.currentRoundNumber.set(roundEndData.roundNumber + 1);
        this.activeConfigValue.set(roundEndData.roundContext);
        this.roundScoresLog.set(roundEndData.playerScores); // Populates the real-time scoreboard
        break;

      case EventType.GAME_FINISH:
        const finishData = event.data as GameFinish;
        this.finalWinnerDetails.set(finishData);
        this.activeTurnPlayer.set(null); // Nobody retains turn rights
        break;
    }
  }

  /**
   * Reset local storage state buffers between evaluations
   */
  public resetLobbySession(): void {
    this.gameId.set(null);
    this.totalRounds.set(0);
    this.currentRoundNumber.set(1);
    this.activeTurnPlayer.set(null);
    this.activeConfigValue.set(null);
    this.playersInLobby.set([]);
    this.roundScoresLog.set([]);
    this.finalWinnerDetails.set(null);
    this.displayedConfigs.set([]);
  }
}
