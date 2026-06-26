import { Component, input, output, signal } from '@angular/core';

/**
 * Reusable participant table with status and scoring.
 *
 * Covers jury-type subjects: talent show, ice-skating, exam correction, etc.
 * Shows a list of participants with name, status, and score.
 * Allows selecting a participant and adding a score via the (addScore) event.
 *
 * Usage:
 *   <app-participant-table
 *     [participants]="participantList"
 *     [juryLabel]="'Execution'"
 *     [allowDuplicateScore]="false"
 *     (addScore)="onAddScore($event)">
 *   </app-participant-table>
 *
 * Status flow: 'NO RESULTS' → 'PENDING' → total score (finished)
 * Adapt statusLabels input to match your subject's terminology.
 */

// -- Each participant row in the table --
export interface Participant {
  id: number;
  name: string;
  status: string;        // e.g. 'NO RESULTS', 'PENDING', 'FINISHED', or custom
  score: number | null;  // score given by THIS jury member (null = not yet scored)
  totalScore: number | null; // total across all jury members (null = not all scored)
}

// -- Emitted when jury member adds a score --
export interface ScoreEvent {
  participantId: number;
  score: number;
}

@Component({
  selector: 'app-participant-table',
  standalone: true,
  template: `
    <div class="pt-wrapper">
      @if (juryLabel()) {
        <h4 class="jury-label">{{ juryLabel() }}</h4>
      }

      <!-- Participant list table -->
      <table class="pt-table">
        <thead>
          <tr>
            <th>#</th>
            <th>Name</th>
            <th>Status</th>
            <th>Score</th>
            @if (showTotalScore()) { <th>Total</th> }
            <th></th>
          </tr>
        </thead>
        <tbody>
          @for (p of participants(); track p.id) {
            <tr [class.selected]="selectedId() === p.id"
                [class.finished]="isFinished(p)">
              <td>{{ p.id }}</td>
              <td>{{ p.name }}</td>
              <td>
                <span class="status-badge" [class]="'status-' + statusClass(p.status)">
                  {{ p.status }}
                </span>
              </td>
              <td>{{ p.score !== null ? p.score : '—' }}</td>
              @if (showTotalScore()) {
                <td>{{ p.totalScore !== null ? p.totalScore : '—' }}</td>
              }
              <td>
                @if (canScore(p)) {
                  <button class="btn-score" (click)="selectParticipant(p)">
                    Add Score
                  </button>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>

      <!-- Score input form (shown when a participant is selected) -->
      @if (selectedId() !== null) {
        <div class="score-form">
          <span>Score for <strong>{{ selectedName() }}</strong>:</span>
          <input type="number"
                 [value]="scoreInput()"
                 (input)="scoreInput.set($any($event.target).valueAsNumber)"
                 [min]="minScore()" [max]="maxScore()"
                 placeholder="Enter score" />
          <button class="btn-submit" (click)="submitScore()" [disabled]="scoreInput() === null">
            Submit
          </button>
          <button class="btn-cancel" (click)="cancelSelection()">Cancel</button>
          @if (errorMsg()) {
            <span class="error">{{ errorMsg() }}</span>
          }
        </div>
      }
    </div>
  `,
  styles: [`
    .pt-wrapper { font-family: sans-serif; }
    .jury-label { margin: 0 0 8px; }
    .pt-table { width: 100%; border-collapse: collapse; margin-bottom: 12px; }
    .pt-table th, .pt-table td {
      padding: 8px 12px; border-bottom: 1px solid #e0e0e0; text-align: left;
    }
    .pt-table th { background: #f5f5f5; font-weight: 600; }
    tr.selected { background: #e3f2fd; }
    tr.finished { opacity: 0.7; }

    /* Status badge colors — adapt class names per subject */
    .status-badge {
      padding: 2px 8px; border-radius: 12px; font-size: 0.85em; font-weight: 500;
    }
    .status-noresults    { background: #ffecb3; color: #f57f17; }
    .status-pending      { background: #bbdefb; color: #1565c0; }
    .status-finished     { background: #c8e6c9; color: #2e7d32; }
    .status-presenting   { background: #e1bee7; color: #7b1fa2; }
    .status-default      { background: #eeeeee; color: #616161; }
    /* Ski-jumping statuses */
    .status-nojumps      { background: #ffecb3; color: #f57f17; }
    .status-firstjump    { background: #b3e5fc; color: #0277bd; }
    /* Corector statuses */
    .status-ok           { background: #c8e6c9; color: #2e7d32; font-weight: 700; }
    .status-recorectare  { background: #ffcdd2; color: #c62828; font-weight: 700; }
    .status-graded       { background: #d1c4e9; color: #4527a0; }

    .score-form {
      display: flex; align-items: center; gap: 8px;
      padding: 12px; background: #fafafa; border-radius: 6px; border: 1px solid #e0e0e0;
    }
    .score-form input {
      width: 80px; padding: 6px; border: 1px solid #bbb; border-radius: 4px;
    }
    .btn-score {
      padding: 4px 12px; background: #1976d2; color: white;
      border: none; border-radius: 4px; cursor: pointer; font-size: 0.85em;
    }
    .btn-score:hover { background: #1565c0; }
    .btn-submit {
      padding: 6px 16px; background: #388e3c; color: white;
      border: none; border-radius: 4px; cursor: pointer;
    }
    .btn-submit:disabled { opacity: 0.5; cursor: not-allowed; }
    .btn-cancel {
      padding: 6px 12px; background: #757575; color: white;
      border: none; border-radius: 4px; cursor: pointer;
    }
    .error { color: #d32f2f; font-size: 0.85em; }
  `]
})
export class ParticipantTableComponent {
  // -- Inputs --
  readonly participants = input<Participant[]>([]);
  readonly juryLabel = input('');
  readonly showTotalScore = input(true);
  readonly allowDuplicateScore = input(false);
  readonly minScore = input(0);
  readonly maxScore = input(10);
  readonly finishedStatuses = input<string[]>(['FINISHED']);
  readonly scorableStatuses = input<string[]>(['NO RESULTS', 'PENDING']);

  // -- Outputs --
  readonly addScore = output<ScoreEvent>();

  // -- Internal state --
  readonly selectedId = signal<number | null>(null);
  readonly selectedName = signal('');
  readonly scoreInput = signal<number | null>(null);
  readonly errorMsg = signal('');

  /** Map status string to a CSS class suffix. Extend for new subjects. */
  statusClass(status: string): string {
    const s = status.toUpperCase().replace(/\s+/g, '');
    if (s === 'NORESULTS' || s === 'NOPRESENTATION' || s === 'NOPRESENTATIONYET') return 'noresults';
    if (s === 'PENDING') return 'pending';
    if (s === 'FINISHED') return 'finished';
    if (s === 'PRESENTING') return 'presenting';
    // Ski-jumping
    if (s === 'NOJUMPS') return 'nojumps';
    if (s === 'FIRSTJUMP' || s.startsWith('FIRSTJUMP')) return 'firstjump';
    // Corector
    if (s === 'OK') return 'ok';
    if (s === 'RECORECTARE') return 'recorectare';
    if (s === 'GRADED') return 'graded';
    return 'default';
  }

  isFinished(p: Participant): boolean {
    return this.finishedStatuses().includes(p.status);
  }

  canScore(p: Participant): boolean {
    if (!this.scorableStatuses().includes(p.status)) return false;
    if (!this.allowDuplicateScore() && p.score !== null) return false;
    return true;
  }

  selectParticipant(p: Participant) {
    this.selectedId.set(p.id);
    this.selectedName.set(p.name);
    this.scoreInput.set(null);
    this.errorMsg.set('');
  }

  cancelSelection() {
    this.selectedId.set(null);
    this.scoreInput.set(null);
    this.errorMsg.set('');
  }

  submitScore() {
    const score = this.scoreInput();
    const id = this.selectedId();
    if (score === null || id === null) return;
    if (score < this.minScore() || score > this.maxScore()) {
      this.errorMsg.set(`Score must be between ${this.minScore()} and ${this.maxScore()}`);
      return;
    }
    this.addScore.emit({ participantId: id, score });
    this.cancelSelection();
  }
}
