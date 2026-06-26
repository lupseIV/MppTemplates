import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import { Game, ConfigValue, MoveResult, ConfigItem, PositionDto } from '../models/models';

@Injectable({ providedIn: 'root' })
export class GameService {

  private readonly api = inject(ApiService);

  // ── Game lifecycle ──────────────────────────────────────────────

  createGame(): Observable<Game> {
    return this.api.post<Game>('/game/create', {});
  }

  joinGame(gameId: number, alias: string): Observable<Game> {
    return this.api.post<Game>(`/game/${gameId}/join`, { alias });
  }

  getGame(gameId: number): Observable<Game> {
    return this.api.get<Game>(`/game/${gameId}`);
  }

  getWaitingGames(): Observable<any[]> {
    return this.api.get<any[]>('/game/waiting');
  }

  // ── Config selection (Cerinta 2) ────────────────────────────────

  selectConfig(gameId: number, configIndex: number, config: ConfigValue[]): Observable<Game> {
    return this.api.post<Game>(`/game/${gameId}/config/select`, { configIndex, config });
  }

  // ── Moves (Cerinta 3) ──────────────────────────────────────────

  processMove(gameId: number, alias: string,
              row: number | null, col: number | null,
              value: string | null): Observable<MoveResult> {
    return this.api.post<MoveResult>(`/game/${gameId}/move`, { alias, row, col, value });
  }

  // ── REST 1 (Cerinta 5): games with >= minPoints ────────────────

  getPlayerGames(alias: string, minPoints: number = 5): Observable<any[]> {
    return this.api.get<any[]>(`/stats/players/${alias}/games?minPoints=${minPoints}`);
  }

  // ── REST 2 (Cerinta 6): add configuration ─────────────────────

  addConfiguration(numPlayers: number, values: number[]): Observable<any> {
    return this.api.post<any>('/configs', { numPlayers, values });
  }
}
