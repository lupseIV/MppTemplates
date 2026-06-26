import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { GameService } from '../../services/game.service';

@Component({
  selector: 'app-rest2-page',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="rest2-container">
      <h2>Adaugare Configuratie (REST 2)</h2>

      <div class="form-section">
        <div class="form-row">
          <label>Numar jucatori (N):</label>
          <input type="number" [(ngModel)]="numPlayers" placeholder="ex: 2" min="1" />
        </div>

        <div class="form-row">
          <label>Valori (2*N valori naturale nenule, separate prin virgula):</label>
          <input [(ngModel)]="valuesInput"
                 [placeholder]="'ex: ' + examplePlaceholder()" />
        </div>

        <p class="hint">
          Pentru N={{ numPlayers }} jucatori, trebuie sa introduci exact {{ numPlayers * 2 }} valori.
        </p>

        <button class="btn-submit" (click)="submit()" [disabled]="!canSubmit()">
          Adauga Configuratie
        </button>

        @if (error()) { <p class="error">{{ error() }}</p> }
        @if (success()) { <p class="success">{{ success() }}</p> }
      </div>

      <div class="examples">
        <h4>Exemple:</h4>
        <p class="ok">Configuratia (2, "24, 12, 5, 6") — corecta (N=2, 4 valori)</p>
        <p class="bad">Configuratia (3, "13, 5, 20, 1, 8") — incorecta (N=3 necesita 6 valori, are 5)</p>
      </div>
    </div>
  `,
  styles: [`
    .rest2-container { max-width: 500px; margin: 20px auto; font-family: sans-serif; }
    .form-section {
      padding: 16px; border: 1px solid #e0e0e0; border-radius: 8px;
      background: #fafafa; margin-bottom: 16px;
    }
    .form-row { display: flex; flex-direction: column; margin-bottom: 12px; }
    .form-row label { font-weight: 500; margin-bottom: 4px; font-size: .9em; }
    .form-row input { padding: 8px; border: 1px solid #ccc; border-radius: 4px; }
    .hint { color: #666; font-size: .85em; font-style: italic; }
    .btn-submit {
      padding: 8px 20px; background: #1976d2; color: white;
      border: none; border-radius: 4px; cursor: pointer; margin-top: 8px;
    }
    .btn-submit:disabled { opacity: .5; cursor: not-allowed; }
    .error { color: #d32f2f; margin-top: 8px; }
    .success { color: #2e7d32; margin-top: 8px; }
    .examples { font-size: .9em; }
    .ok { color: #2e7d32; }
    .bad { color: #d32f2f; }
  `]
})
export class Rest2PageComponent {
  private readonly gameApi = inject(GameService);

  numPlayers = 2;
  valuesInput = '';
  readonly error = signal<string | null>(null);
  readonly success = signal<string | null>(null);

  examplePlaceholder(): string {
    const count = this.numPlayers * 2;
    return Array.from({ length: count }, (_, i) => (i + 1) * 5).join(', ');
  }

  canSubmit(): boolean {
    return this.numPlayers > 0 && this.valuesInput.trim().length > 0;
  }

  submit(): void {
    this.error.set(null);
    this.success.set(null);

    const values = this.valuesInput.split(',')
      .map(v => parseInt(v.trim(), 10))
      .filter(v => !isNaN(v));

    const expected = this.numPlayers * 2;
    if (values.length !== expected) {
      this.error.set(
        `Trebuie exact ${expected} valori (2 * ${this.numPlayers}), dar s-au introdus ${values.length}.`
      );
      return;
    }

    if (values.some(v => v <= 0)) {
      this.error.set('Toate valorile trebuie sa fie numere naturale nenule (> 0).');
      return;
    }

    this.gameApi.addConfiguration(this.numPlayers, values).subscribe({
      next: res => {
        this.success.set(res.message || 'Configuratie adaugata cu succes!');
        this.valuesInput = '';
      },
      error: err => this.error.set(err.message),
    });
  }
}
