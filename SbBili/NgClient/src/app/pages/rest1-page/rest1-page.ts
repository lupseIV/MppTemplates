import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { GameService } from '../../services/game.service';

@Component({
  selector: 'app-rest1-page',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="rest1-container">
      <h2>Jocuri cu cel putin 5 puncte (REST 1)</h2>

      <div class="search-bar">
        <input [(ngModel)]="aliasInput" placeholder="Porecla jucatorului" (keyup.enter)="search()" />
        <button (click)="search()" [disabled]="!aliasInput">Cauta</button>
        @if (error()) { <span class="error">{{ error() }}</span> }
      </div>

      @if (games().length) {
        @for (g of games(); track g.gameId) {
          <div class="game-card">
            <div class="game-header">
              <strong>Joc #{{ g.gameId }}</strong>
              <span>Total: {{ g.totalPoints }} pts</span>
              <span>Castigator: {{ g.winner }}</span>
              <span [class.won]="g.won">{{ g.won ? 'Castigat' : 'Pierdut' }}</span>
            </div>
            <table class="rounds-table">
              <thead>
                <tr>
                  <th>Runda</th>
                  <th>Pozitia</th>
                  <th>Punctaj</th>
                </tr>
              </thead>
              <tbody>
                @for (r of g.rounds; track r.roundNumber) {
                  <tr>
                    <td>{{ r.roundNumber }}</td>
                    <td>{{ r.position >= 0 ? r.position : 'start' }}</td>
                    <td [class.positive]="r.points > 0" [class.negative]="r.points < 0">
                      {{ r.points }}
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      }

      @if (searched() && games().length === 0) {
        <p class="muted">Niciun joc gasit cu cel putin 5 puncte pentru "{{ lastSearched() }}".</p>
      }
    </div>
  `,
  styles: [`
    .rest1-container { max-width: 700px; margin: 20px auto; font-family: sans-serif; }
    .search-bar { display: flex; gap: 8px; align-items: center; margin-bottom: 16px; }
    .search-bar input { padding: 8px; border: 1px solid #ccc; border-radius: 4px; flex: 1; max-width: 300px; }
    .search-bar button { padding: 8px 16px; background: #1976d2; color: white; border: none; border-radius: 4px; cursor: pointer; }
    .search-bar button:disabled { opacity: .5; }
    .error { color: #d32f2f; font-size: .9em; }
    .muted { color: #888; font-style: italic; }

    .game-card {
      border: 1px solid #e0e0e0; border-radius: 8px; padding: 12px;
      margin-bottom: 12px; background: #fafafa;
    }
    .game-header {
      display: flex; gap: 16px; align-items: center; margin-bottom: 8px;
      flex-wrap: wrap;
    }
    .won { color: #2e7d32; font-weight: bold; }

    .rounds-table { width: 100%; border-collapse: collapse; }
    .rounds-table th, .rounds-table td {
      padding: 6px 12px; border-bottom: 1px solid #eee; text-align: left;
    }
    .rounds-table th { background: #f0f0f0; font-size: .9em; }
    .positive { color: #2e7d32; font-weight: 500; }
    .negative { color: #d32f2f; font-weight: 500; }
  `]
})
export class Rest1PageComponent {
  private readonly gameApi = inject(GameService);

  aliasInput = '';
  readonly games = signal<any[]>([]);
  readonly error = signal<string | null>(null);
  readonly searched = signal(false);
  readonly lastSearched = signal('');

  search(): void {
    if (!this.aliasInput.trim()) return;
    this.error.set(null);
    this.searched.set(true);
    this.lastSearched.set(this.aliasInput.trim());

    this.gameApi.getPlayerGames(this.aliasInput.trim(), 5).subscribe({
      next: games => this.games.set(games),
      error: err => {
        this.error.set(err.message);
        this.games.set([]);
      },
    });
  }
}
