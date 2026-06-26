import {Component, inject, OnInit, OnDestroy, signal} from '@angular/core';
import {ApiService} from '../../services/api.service';
import {WebSocketService} from '../../services/websocket.service';
import {Participant} from '../../models/participant';
import {ParticipantUpdateEvent, ErrorEvent} from '../../models/events';
import {FormsModule} from '@angular/forms';

@Component({
  selector: 'app-game',
  imports: [FormsModule],
  styles: `
    table { border-collapse: collapse; width: 100%; }
    th, td { border: 1px solid #ccc; padding: 8px; text-align: left; }
    input[type=number] { width: 60px; }
    .error { color: red; margin: 10px 0; }
    .status-no-results { color: gray; }
    .status-pending { color: orange; }
    .status-fully-graded { color: green; font-weight: bold; }
  `,
  template: `
    <h2>Participants</h2>

    @if (errorMessage()) {
      <p class="error">{{ errorMessage() }}</p>
    }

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
            @if (p.gradingStatus === 'FULLY_GRADED' && p.totalScore !== null) {
              Total: {{ p.totalScore }}
            } @else {
              {{ p.gradingStatus }}
            }
          </td>
          <td>
            @if (p.gradingStatus !== 'FULLY_GRADED') {
              <input type="number" min="1" max="10" [(ngModel)]="grades[p.id]">
            }
          </td>
          <td>
            @if (p.gradingStatus !== 'FULLY_GRADED') {
              <button (click)="submitGrade(p)">Grade</button>
            }
          </td>
        </tr>
      }
    </table>
  `
})
export class GradingComponent implements OnInit, OnDestroy {
  private api = inject(ApiService);
  private ws = inject(WebSocketService);

  participants = signal<Participant[]>([]);
  grades: Record<number, number> = {};
  errorMessage = signal<string | null>(null);

  ngOnInit() {
    // Load participants via REST
    this.api.get<Participant[]>('/participants').subscribe(list => {
      this.participants.set(list);
    });

    // Connect WebSocket and subscribe
    this.ws.connect(() => {
      // Broadcast: participant updated
      this.ws.subscribe<ParticipantUpdateEvent>('/topic/updates', event => {
        if (event.type === 'PARTICIPANT_UPDATE' && event.participant) {
          this.participants.update(list =>
            list.map(p => p.id === event.participant.id ? event.participant : p)
          );
        }
      });

      // Personal: error notifications (duplicate grade, etc.)
      this.ws.subscribe<ErrorEvent>('/user/queue/notify', event => {
        if (event.type === 'ERROR') {
          this.errorMessage.set(event.message);
          setTimeout(() => this.errorMessage.set(null), 5000);
        }
      });
    });
  }

  submitGrade(p: Participant) {
    const score = this.grades[p.id];
    if (score == null) return;
    this.errorMessage.set(null);
    this.ws.send('action', {type: 'ADD_SCORE', participantId: p.id, score});
  }

  ngOnDestroy() {
    this.ws.disconnect();
  }
}
