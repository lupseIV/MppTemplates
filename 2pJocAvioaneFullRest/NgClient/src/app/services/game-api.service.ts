import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import { GameDto, LoginResponse } from '../models/models';

@Injectable({ providedIn: 'root' })
export class GameApiService extends ApiService {
  login(username: string, password: string): Observable<LoginResponse> {
    return this.post<LoginResponse>('/auth/login', { username, password });
  }

  getGamesByPlayer(username: string): Observable<GameDto[]> {
    return this.get<GameDto[]>(`/games/player/${username}`);
  }
}
