import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import { Game, GameSummary, MoveResult, ConfigItem, PositionDto } from '../models/models';

/**
 * Game-specific API calls — wraps ApiService CRUD helpers.
 *
 * Adapt per subject:
 *   - Change endpoint paths if your controller uses different routes
 *   - Add subject-specific methods (e.g. getHand, submitGuess)
 *   - processMove() params match MainService.processMove() on the backend
 */
@Injectable({ providedIn: 'root' })
export class GameService {

  private readonly api = inject(ApiService);

  // ── Game lifecycle ──────────────────────────────────────────────────────

  createGame(): Observable<Game> {
    return this.api.post<Game>('/game/create', {});
  }

  joinGame(gameId: number, alias: string): Observable<Game> {
    return this.api.post<Game>(`/game/${gameId}/join`, { alias });
  }

  getGame(gameId: number): Observable<Game> {
    return this.api.get<Game>(`/game/${gameId}`);
  }

  getWaitingGames(): Observable<Game[]> {
    return this.api.get<Game[]>('/game/waiting');
  }

  // ── Moves ───────────────────────────────────────────────────────────────

  /**
   * Send a move to the server.
   * Pass null for fields your game doesn't use (row/col for non-grid, value for grid-only).
   */
  processMove(gameId: number, alias: string,
              row: number | null, col: number | null,
              value: string | null): Observable<MoveResult> {
    return this.api.post<MoveResult>(`/game/${gameId}/move`, { alias, row, col, value });
  }

  // ── Pattern C: Config before start ──────────────────────────────────────

  /**
   * Submit player config during CONFIGURING phase (e.g. boat positions for Barcute).
   */
  submitConfig(gameId: number, alias: string, positions: number[][]): Observable<void> {
    return this.api.post<void>(`/game/${gameId}/config/submit`, { alias, positions });
  }

  // ── REST 2: Config CRUD ─────────────────────────────────────────────────

  addPositionConfig(gameId: number, coords: number[][], owner: string,
                    label: string | null): Observable<PositionDto[]> {
    return this.api.post<PositionDto[]>(`/game/${gameId}/config/positions`, { coords, owner, label });
  }

  addItemConfig(gameId: number, values: string[], numericValues: number[] | null,
                owner: string): Observable<ConfigItem[]> {
    return this.api.post<ConfigItem[]>(`/game/${gameId}/config/items`, { values, numericValues, owner });
  }

  // ── REST 1: Stats / History ─────────────────────────────────────────────

  getPlayerGames(alias: string): Observable<GameSummary[]> {
    return this.api.get<GameSummary[]>(`/stats/players/${alias}/games`);
  }

  getWonGames(alias: string): Observable<GameSummary[]> {
    return this.api.get<GameSummary[]>(`/stats/players/${alias}/games?won=true`);
  }
}
