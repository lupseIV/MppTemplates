import {Component, effect, inject, OnDestroy, OnInit, signal} from '@angular/core';
import {ApiService} from '../../services/api.service';
import {WebSocketService} from '../../services/websocket.service';
import {Participant, ParticipantTableComponent, ScoreEvent} from '../participant-table/participant-table.component';

/**
 * ══════════════════════════════════════════════════════════════════
 * BOILERPLATE MAIN COMPONENT — copy, rename, adapt for your exam.
 *
 * Shows:
 *   1. Loading data via REST on init
 *   2. Handling WebSocket events via effect() + signal
 *   3. POST mutation that triggers a server broadcast
 * ══════════════════════════════════════════════════════════════════
 *
 * Replace:
 *   - items / ItemDto with your actual entity
 *   - API paths with your endpoints
 *   - Template with your exam UI
 */

// TODO: replace with your actual DTO
interface ItemDto {
  id: number;
  name: string;
}

@Component({
  selector: 'app-main',
  imports: [ParticipantTableComponent],
  template: `
    <h2>Notare lucrari</h2>

    @if (api.error()) { <p style="color:red">{{ api.error() }}</p> }

    <app-participant-table
      [participants]="participantList()"
      [juryLabel]="'Grading'"
      [allowDuplicateScore]="true"
      [showTotalScore]="false"
      [finishedStatuses]="['FINISHED', 'GRADED', 'OK']"
      [scorableStatuses]="['PENDING', 'RECORECTARE']"
      (addScore)="onAddScore($event)">
    </app-participant-table>
  `
})
export class MainComponent implements OnInit, OnDestroy {
  api = inject(ApiService);
  ws = inject(WebSocketService);

  participantList = signal<Participant[]>([]);

  constructor() {
    // ── Reactive event handler ──────────────────────────────────────────
    // Runs every time ws.incomingEvent() changes (i.e. a new broadcast arrives)
    effect(() => {
      const event = this.ws.incomingEvent();
      if (!event) return;

      if (event.type === 'SCORE_SUBMITTED' && event.data) {
        const payload = event.data as ScoreEvent;
        this.participantList.update(list =>
          list.map(p => {
            if (p.id === payload.participantId) {
              return {
                ...p,
                score: payload.score,
                status: payload.status
              };
            }
            return p;
          }))
      }
    });
  }

  ngOnInit() {
    this.api.get<Participant[]>('/scoring/participants').subscribe({
      next: (data) => {
        console.log('Loaded participants:', data);
        this.participantList.set(data);
      },
      error: (err) => {
        console.error('Failed to load participants', err);
      }
    });
  }

  onAddScore(event: { participantId: number; score: number }) {
    this.api.post(`/scoring/participants/${event.participantId}/score`, { score: event.score, juryAlias : localStorage.getItem('username') })
      .subscribe({
        next: () => {
          console.log(`Score ${event.score} added for participant ${event.participantId}`);
        },
        error: (err) => {
          console.error('Error adding score:', err);
        }
      });
  }

  ngOnDestroy() {
    this.ws.disconnect();
  }
}
