import { Component, effect, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { ApiService } from '../../services/api.service';
import { WebSocketService } from '../../services/websocket.service';
import {Participant} from '../../models/participant';
import {FormsModule} from '@angular/forms';
import {GameEvent} from '../../models/models';

/**
 * ══════════════════════════════════════════════════════════════════
 * BOILERPLATE MAIN COMPONENT — copy, rename, adapt for your exam.
 *
 * Shows:
 *   1. Game lifecycle via REST (create / join / move)
 *   2. Handling all game events via effect() + signal
 *   3. Patterns A-E commented examples
 *
 * Replace:
 *   - Template with your exam UI (integrate reusable components)
 *   - processMove() call params with your game's input
 *   - Event handlers with your game's specific logic
 * ══════════════════════════════════════════════════════════════════
 */
@Component({
  selector: 'app-main',
  imports: [
    FormsModule
  ],
  template: `
    <h2>Participants</h2>
    <h3>Category: {{ category() }}</h3>

    @if (errorMessage()) {
      <p class="error">{{ errorMessage() }}</p>
    }
    <input type="text" [(ngModel)]="status" placeholder="Enter status">
    <button type="submit" (click)="onFilterByStatus()"> Filtrare dupa status</button>
    <input type="number" [(ngModel)]="grade" min="0" max="10" placeholder="PLace grade">
    <table>
      <tr>
        <th>Name</th>
        <th>Status</th>
        <th>Grade</th>
        <th></th>
      </tr>
      @for (p of participants(); track p.id) {
        <tr>
          <td>{{ p.firstName }} {{ p.lastName }}</td>
          <td [class]="'status-' + p.gradingStatus.toLowerCase().replace('_', '-')">
            @if ((p.gradingStatus === 'ONE_JUMP' || p.gradingStatus === 'FINISHED') && p.score !== null) {
              {{ p.gradingStatus }} - {{ p.score }}
            } @else {
              {{ p.gradingStatus }}
            }
          </td>
          <td>
            @if (p.gradingStatus !== 'FINISHED') {

              <button (click)="onCreate(p.id)">Grade</button>
            }
          </td>
        </tr>
      }
    </table>
  `
})
export class MainComponent implements OnInit, OnDestroy {
  readonly api = inject(ApiService);
  readonly ws = inject(WebSocketService);

  // ── Game state signals ────────────────────────────────────────────────
  readonly username = signal<string>(localStorage.getItem('username') || '');
  readonly category = signal<string>(localStorage.getItem('category') || '');
  readonly participants = signal<Participant[]>([]);
  errorMessage = signal<string | null>(null);
  grade = signal<number>(0);
  status = signal<string>('');

  onFilterByStatus() {
    if (this.status() === '') return;
    this.api.get<Participant[]>(`/participants?status=${this.status()}`).subscribe(list => {
      this.participants.set(list);
    });
  }

  constructor() {
    // ── Broadcast event handler ─────────────────────────────────────────
    effect(() => {
      const event = this.ws.incomingEvent();
      if (!event) return;
      this.handleGameEvent(event as unknown as GameEvent);
    });
  }

  ngOnInit() {
    this.api.get<Participant[]>('/participants').subscribe({
      next : list => {
      this.participants.set(list);
    },
    error: error => {
      this.errorMessage.set(error.error.message);
      }
    });
  }

  ngOnDestroy() {
    this.ws.disconnect();
  }

  // ══════════════════════════════════════════════════════════════════════
  // EVENT HANDLERS
  // ══════════════════════════════════════════════════════════════════════

  private handleGameEvent(event: GameEvent): void {
    switch (event.type) {
      case 'NEW_GRADE':
        console.log('Player joined:', event.data);
        break;
      case 'FULLY_GRADED_JUMP':
        console.log('Fully grade:', event.data);
        this.participants.update(list => {
          const participant = event.data as Participant;
          return list.map(p => p.id === participant.id ? participant : p);
          }
        );
      break;
    }

  }
  onCreate(id : number): void {
    this.api.post(`/participants/${id}/grade`,
      { grade: this.grade() }).subscribe({
      error : err  => {
        this.errorMessage.set(err.message);
      }
    });
  }
}
