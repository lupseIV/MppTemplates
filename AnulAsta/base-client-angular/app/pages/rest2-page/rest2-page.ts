import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { GameService } from '../../services/game.service';
import { ApiService } from '../../services/api.service';

/**
 * ══════════════════════════════════════════════════════════════════
 * REST 2 PAGE — Config CRUD form with validation.
 *
 * Matches the exam's "REST 2" requirement:
 *   POST /api/config/items     → add config items with validation
 *   POST /api/config/positions → add position config with validation
 *
 * ── WHAT TO MODIFY ──────────────────────────────────────────────
 *   1. Form fields: match your subject's config data shape
 *   2. Validation: add client-side checks before submit
 *   3. Response display: show server response/errors
 * ══════════════════════════════════════════════════════════════════
 */
@Component({
  selector: 'app-rest2-page',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="rest2-container">
      <h2>Config Management (REST 2)</h2>

      <!-- ═══ FORM: Add Items ════════════════════════════════════════ -->
      <div class="form-section">
        <h3>Add Config Items</h3>
        <p class="hint">★ CUSTOMIZE: change fields to match your subject's config.</p>

        <div class="form-row">
          <label>Game ID:</label>
          <input type="number" [(ngModel)]="itemGameId" placeholder="Game ID" />
        </div>

        <div class="form-row">
          <label>Owner:</label>
          <input [(ngModel)]="itemOwner" placeholder="Owner (e.g. player alias)" />
        </div>

        <div class="form-row">
          <label>Values (comma-separated):</label>
          <input [(ngModel)]="itemValues" placeholder="e.g. Romania, Bulgaria, Serbia" />
        </div>

        <div class="form-row">
          <label>Numeric values (comma-separated, optional):</label>
          <input [(ngModel)]="itemNumericValues" placeholder="e.g. 5, 3, 8" />
        </div>

        <button class="btn-submit" (click)="submitItems()" [disabled]="!canSubmitItems()">
          Add Items
        </button>

        @if (itemError()) { <p class="error">{{ itemError() }}</p> }
        @if (itemSuccess()) { <p class="success">{{ itemSuccess() }}</p> }
      </div>

      <!-- ═══ FORM: Add Positions ════════════════════════════════════ -->
      <div class="form-section">
        <h3>Add Position Config</h3>
        <p class="hint">★ CUSTOMIZE: for grid-based config (boat placement, object positions).</p>

        <div class="form-row">
          <label>Game ID:</label>
          <input type="number" [(ngModel)]="posGameId" placeholder="Game ID" />
        </div>

        <div class="form-row">
          <label>Owner:</label>
          <input [(ngModel)]="posOwner" placeholder="Owner" />
        </div>

        <div class="form-row">
          <label>Label (optional):</label>
          <input [(ngModel)]="posLabel" placeholder="e.g. boat, pit, obstacle" />
        </div>

        <div class="form-row">
          <label>Coordinates (row,col pairs, semicolon-separated):</label>
          <input [(ngModel)]="posCoords" placeholder="e.g. 0,1; 0,2; 0,3" />
        </div>

        <button class="btn-submit" (click)="submitPositions()" [disabled]="!canSubmitPositions()">
          Add Positions
        </button>

        @if (posError()) { <p class="error">{{ posError() }}</p> }
        @if (posSuccess()) { <p class="success">{{ posSuccess() }}</p> }
      </div>

      <!-- ═══ RESPONSE DISPLAY ═══════════════════════════════════════ -->
      @if (lastResponse()) {
        <div class="response-section">
          <h3>Server Response</h3>
          <pre>{{ lastResponse() }}</pre>
        </div>
      }
    </div>
  `,
  styles: [`
    .rest2-container { max-width: 600px; margin: 20px auto; font-family: sans-serif; }
    .form-section {
      margin-bottom: 24px; padding: 16px;
      border: 1px solid #e0e0e0; border-radius: 8px; background: #fafafa;
    }
    .form-section h3 { margin: 0 0 12px; }
    .hint { color: #888; font-size: .85em; font-style: italic; margin-bottom: 12px; }
    .form-row { display: flex; flex-direction: column; margin-bottom: 10px; }
    .form-row label { font-weight: 500; margin-bottom: 4px; font-size: .9em; }
    .form-row input {
      padding: 8px; border: 1px solid #ccc; border-radius: 4px;
    }
    .btn-submit {
      padding: 8px 20px; background: #1976d2; color: white;
      border: none; border-radius: 4px; cursor: pointer; margin-top: 4px;
    }
    .btn-submit:disabled { opacity: .5; cursor: not-allowed; }
    .btn-submit:hover:not(:disabled) { background: #1565c0; }
    .error { color: #d32f2f; margin-top: 8px; }
    .success { color: #2e7d32; margin-top: 8px; }

    .response-section {
      padding: 12px; background: #f5f5f5; border-radius: 6px;
      border: 1px solid #e0e0e0;
    }
    .response-section pre {
      white-space: pre-wrap; word-break: break-word;
      font-size: .85em; max-height: 300px; overflow-y: auto;
    }
  `]
})
export class Rest2PageComponent {

  private readonly gameApi = inject(GameService);
  private readonly api = inject(ApiService);

  // ── Item form state ───────────────────────────────────────────────────
  itemGameId: number | null = null;
  itemOwner = '';
  itemValues = '';
  itemNumericValues = '';
  readonly itemError = signal<string | null>(null);
  readonly itemSuccess = signal<string | null>(null);

  // ── Position form state ───────────────────────────────────────────────
  posGameId: number | null = null;
  posOwner = '';
  posLabel = '';
  posCoords = '';
  readonly posError = signal<string | null>(null);
  readonly posSuccess = signal<string | null>(null);

  readonly lastResponse = signal<string | null>(null);

  canSubmitItems(): boolean {
    return this.itemGameId !== null && this.itemOwner.trim() !== '' && this.itemValues.trim() !== '';
  }

  canSubmitPositions(): boolean {
    return this.posGameId !== null && this.posOwner.trim() !== '' && this.posCoords.trim() !== '';
  }

  submitItems(): void {
    this.itemError.set(null);
    this.itemSuccess.set(null);

    const values = this.itemValues.split(',').map(v => v.trim()).filter(v => v);
    const numericValues = this.itemNumericValues.trim()
      ? this.itemNumericValues.split(',').map(v => parseInt(v.trim(), 10))
      : null;

    // ★ CUSTOMIZE: add client-side validation
    if (values.length === 0) {
      this.itemError.set('At least one value is required.');
      return;
    }

    this.gameApi.addItemConfig(
      this.itemGameId!,
      values,
      numericValues,
      this.itemOwner.trim()
    ).subscribe({
      next: res => {
        this.itemSuccess.set(`Added ${values.length} items.`);
        this.lastResponse.set(JSON.stringify(res, null, 2));
      },
      error: err => this.itemError.set(err.message),
    });
  }

  submitPositions(): void {
    this.posError.set(null);
    this.posSuccess.set(null);

    // Parse "0,1; 0,2; 0,3" → [[0,1], [0,2], [0,3]]
    const coords: number[][] = this.posCoords.split(';')
      .map(pair => pair.trim().split(',').map(n => parseInt(n.trim(), 10)))
      .filter(pair => pair.length === 2 && pair.every(n => !isNaN(n)));

    if (coords.length === 0) {
      this.posError.set('Enter at least one valid coordinate pair (row,col).');
      return;
    }

    this.gameApi.addPositionConfig(
      this.posGameId!,
      coords,
      this.posOwner.trim(),
      this.posLabel.trim() || null
    ).subscribe({
      next: res => {
        this.posSuccess.set(`Added ${coords.length} positions.`);
        this.lastResponse.set(JSON.stringify(res, null, 2));
      },
      error: err => this.posError.set(err.message),
    });
  }
}
