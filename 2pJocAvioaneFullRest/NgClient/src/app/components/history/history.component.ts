import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { GameApiService } from '../../services/game-api.service';
import { StateService } from '../../services/state.service';
import { GameDto } from '../../models/models';

@Component({
  selector: 'app-history',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <div style="padding:24px;max-width:900px;margin:0 auto">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px">
        <h2>Game History</h2>
        <a routerLink="/game" style="color:#1976d2">Back to Game</a>
      </div>

      <div style="display:flex;gap:8px;margin-bottom:16px">
        <input [(ngModel)]="searchUsername" placeholder="Enter username"
               style="padding:6px;width:200px;border:1px solid #ccc;border-radius:4px" />
        <button (click)="search()"
                style="padding:6px 16px;background:#1976d2;color:white;border:none;border-radius:4px;cursor:pointer">
          Search
        </button>
      </div>

      @if (loading()) {
        <p>Loading...</p>
      }
      @if (error()) {
        <p style="color:red">{{ error() }}</p>
      }
      @if (games().length > 0) {
        <table style="width:100%;border-collapse:collapse">
          <thead>
            <tr style="background:#e3f2fd">
              <th style="padding:8px;border:1px solid #ccc;text-align:left">Game ID</th>
              <th style="padding:8px;border:1px solid #ccc;text-align:left">Player 1</th>
              <th style="padding:8px;border:1px solid #ccc;text-align:left">Plane 1</th>
              <th style="padding:8px;border:1px solid #ccc;text-align:left">Player 2</th>
              <th style="padding:8px;border:1px solid #ccc;text-align:left">Plane 2</th>
              <th style="padding:8px;border:1px solid #ccc;text-align:left">Winner</th>
              <th style="padding:8px;border:1px solid #ccc;text-align:left">State</th>
            </tr>
          </thead>
          <tbody>
            @for (g of games(); track g.gameId) {
              <tr>
                <td style="padding:8px;border:1px solid #ccc;font-size:11px">{{ g.gameId.substring(0,8) }}...</td>
                <td style="padding:8px;border:1px solid #ccc">{{ g.player1Username }}</td>
                <td style="padding:8px;border:1px solid #ccc">{{ g.player1PlanePosition ?? '—' }}</td>
                <td style="padding:8px;border:1px solid #ccc">{{ g.player2Username }}</td>
                <td style="padding:8px;border:1px solid #ccc">{{ g.player2PlanePosition ?? '—' }}</td>
                <td style="padding:8px;border:1px solid #ccc">{{ g.winnerUsername ?? '—' }}</td>
                <td style="padding:8px;border:1px solid #ccc">{{ g.state }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
      @if (!loading() && games().length === 0 && searched()) {
        <p style="color:#888">No games found for "{{ searchUsername }}".</p>
      }
    </div>
  `
})
export class HistoryComponent {
  private api   = inject(GameApiService);
  private state = inject(StateService);

  searchUsername = this.state.username() || '';
  games   = signal<GameDto[]>([]);
  loading = signal(false);
  error   = signal('');
  searched = signal(false);

  search() {
    if (!this.searchUsername) return;
    this.loading.set(true);
    this.error.set('');
    this.searched.set(false);
    this.games.set([]);

    this.api.getGamesByPlayer(this.searchUsername).subscribe({
      next: data => {
        this.games.set(data);
        this.loading.set(false);
        this.searched.set(true);
      },
      error: () => {
        this.error.set('Failed to load games');
        this.loading.set(false);
        this.searched.set(true);
      }
    });
  }
}
