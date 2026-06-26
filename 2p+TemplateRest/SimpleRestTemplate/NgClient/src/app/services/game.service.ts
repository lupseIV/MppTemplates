import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import { Game, MoveResult } from '../models/models';

/**
 * Game API calls — create, join, move, stats.
 * Works with any GameLogic backend implementation.
 */
@Injectable({ providedIn: 'root' })
export class GameService {

  private readonly api = inject(ApiService);

  // ── Game lifecycle ──────────────────────────────────────────────────────

  createGame(totalRounds: number = 1): Observable<Game> {
    return this.api.post<Game>('/game/create', { totalRounds });
  }

  joinGame(gameId: number, alias: string, requiredPlayers: number = 2): Observable<any> {
    return this.api.post<any>(`/game/${gameId}/join`, { alias, requiredPlayers });
  }

  getWaitingGames(): Observable<any[]> {
    return this.api.get<any[]>('/game/waiting');
  }

  // ── Moves ───────────────────────────────────────────────────────────────

  /**
   * Send a move. The body is subject-specific — always includes alias.
   * Add value, extraValue, or any other fields your GameLogic expects.
   */
  processMove(gameId: number, alias: string, value: string | null,
              extra?: Record<string, unknown>): Observable<MoveResult> {
    return this.api.post<MoveResult>(`/game/${gameId}/move`, { alias, value, ...extra });
  }

  // ── State ───────────────────────────────────────────────────────────────

  getState(gameId: number, alias: string): Observable<any> {
    return this.api.get<any>(`/game/${gameId}/state?alias=${alias}`);
  }

  // ── REST stats (exam point 4) ───────────────────────────────────────────

  getGameStats(gameId: number): Observable<any> {
    return this.api.get<any>(`/game/${gameId}/stats`);
  }
}
