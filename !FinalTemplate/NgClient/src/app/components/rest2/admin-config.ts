import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { GameService } from '../../services/game.service';

@Component({
  selector: 'app-admin-config',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div style="padding: 20px; border: 1px solid #cbd5e1; border-radius: 8px; margin: 15px 0; background-color: #fafafa;">
      <h2>🛠️ REST 2: Independent Configuration Asset Manager</h2>
      <p style="color: #64748b; font-size: 13px;">Add new structural configurations directly to the template database vocabulary engine.</p>

      <form (ngSubmit)="onSubmitConfig()" style="display: flex; flex-direction: column; gap: 12px; max-width: 450px;">
        <div>
          <label style="display:block; font-weight:600; margin-bottom: 4px;">Category / Matrix Type Descriptor:</label>
          <input type="text" [(ngModel)]="categoryOrType" name="categoryOrType" placeholder="e.g., Țări or Layout_Variant" required
                 style="width: 100%; padding: 8px; border-radius: 4px; border: 1px solid #cbd5e1;"/>
        </div>

        <div>
          <label style="display:block; font-weight:600; margin-bottom: 4px;">Content Payload Mapping Structure:</label>
          <input type="text" [(ngModel)]="contentValue" name="contentValue" placeholder="e.g., România or 10,20,5,15" required
                 style="width: 100%; padding: 8px; border-radius: 4px; border: 1px solid #cbd5e1;"/>
        </div>

        <div>
          <label style="display:block; font-weight:600; margin-bottom: 4px;">Base Configuration Evaluation Weight (Points):</label>
          <input type="number" [(ngModel)]="points" name="points" min="0"
                 style="width: 100%; padding: 8px; border-radius: 4px; border: 1px solid #cbd5e1;"/>
        </div>

        <button type="submit" style="padding: 10px; background: #2563eb; color: white; font-weight: bold; border: none; border-radius: 4px; cursor: pointer; margin-top: 8px;">
          Persist Asset Element to Database
        </button>
      </form>

      @if (successMessage()) {
        <p style="color: green; font-weight: bold; margin-top: 10px;">✅ {{ successMessage() }}</p>
      }
      @if (failMessage()) {
        <p style="color: red; font-weight: bold; margin-top: 10px;">⚠️ {{ failMessage() }}</p>
      }
    </div>
  `
})
export class AdminConfigComponent {
  private readonly gameService = inject(GameService);

  protected categoryOrType: string = '';
  protected contentValue: string = '';
  protected points: number = 10;

  protected successMessage = signal<string | null>(null);
  protected failMessage = signal<string | null>(null);

  onSubmitConfig(): void {
    this.successMessage.set(null);
    this.failMessage.set(null);

    if (!this.categoryOrType.trim() || !this.contentValue.trim()) {
      this.failMessage.set('All text validation descriptor blocks must be fulfilled.');
      return;
    }

    this.gameService.addIndependentConfig(this.categoryOrType, this.contentValue, this.points).subscribe({
      next: (res) => {
        this.successMessage.set(`Configuration persisted successfully with Generated ID: ${res.id}`);
        this.categoryOrType = '';
        this.contentValue = '';
      },
      error: (err) => {
        this.failMessage.set(err.message || 'Backend rejected creation payload mapping validation constraints.');
      }
    });
  }
}
