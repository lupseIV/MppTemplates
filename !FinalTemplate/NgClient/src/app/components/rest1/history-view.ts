import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { GameService } from '../../services/game.service';
import { Round } from '../../models';

export interface PlayerDto {
  id: number;
  username: string;
  age: number;
}

export interface RoundHistoryDto {
  id: number;
  roundNumber: number;
  roundContextKey: string;
  playerSubmission: string;
  pointsEarned: number;
  player: PlayerDto | null;
}

@Component({
  selector: 'app-history-viewer',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div style="padding: 20px; border: 1px solid #cbd5e1; border-radius: 8px; margin: 15px 0;">
      <h2>📋 REST 1: Flat Timeline History Matrix</h2>

      <div style="display: flex; gap: 10px; margin-bottom: 15px;">
        <div>
          <label style="display:block; font-weight:bold;">Game ID:</label>
          <input type="number" [(ngModel)]="searchGameId" style="padding: 6px; border-radius: 4px; border: 1px solid #ccc;"/>
        </div>
        <div>
          <label style="display:block; font-weight:bold;">Filter Max Rounds:</label>
          <input type="number" [(ngModel)]="filterRounds" style="padding: 6px; border-radius: 4px; border: 1px solid #ccc;"/>
        </div>
        <button (click)="onFetchHistory()" style="align-self: flex-end; padding: 8px 12px; background: #0f172a; color: white; border: none; border-radius: 4px; cursor: pointer;">
          Fetch Game Log Matrix
        </button>
      </div>

      @if (errorMessage()) {
        <p style="color: red; font-weight: bold;">⚠️ {{ errorMessage() }}</p>
      }

      @if (historyLog().length > 0) {
        <table border="1" cellpadding="8" style="border-collapse: collapse; width: 100%; margin-top: 15px;">
          <thead style="background: #f1f5f9;">
            <tr>
              <th>Round #</th>
              <th>Player Alias</th>
              <th>Configuration Target Matrix Context</th>
              <th>Player Move Submission</th>
              <th>Calculated Score Points</th>
            </tr>
          </thead>
          <tbody>
            @for (row of historyLog(); track row.id) {
              <tr>
                <td><strong>Round {{ row.roundNumber }}</strong></td>
                <td>👤 {{ row.player?.username || 'Unknown Player' }}</td>
                <td><code>{{ row.roundContextKey || 'N/A' }}</code></td>
                <td><mark>{{ row.playerSubmission || 'No Submission' }}</mark></td>
                <td><strong style="color: #16a34a;">+{{ row.pointsEarned }} pts</strong></td>
              </tr>
            }
          </tbody>
        </table>
      } @else if (searched()) {
        <p>No logged historical records found match those constraints.</p>
      }
    </div>
  `
})
export class HistoryViewerComponent {
  private readonly gameService = inject(GameService);

  protected searchGameId: number = 1;
  protected filterRounds: number = 3;

  protected historyLog = signal<RoundHistoryDto[]>([]);
  protected errorMessage = signal<string | null>(null);
  protected searched = signal<boolean>(false);

  onFetchHistory(): void {
    this.errorMessage.set(null);
    this.gameService.getFilteredHistory(this.searchGameId, this.filterRounds).subscribe({
      next: (data) => {
        this.historyLog.set(data);
        this.searched.set(true);
      },
      error: (err) => {
        this.errorMessage.set(err.message || 'Failed to pull history archive streams');
      }
    });
  }
}
