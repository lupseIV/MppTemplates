import {Component, computed, effect, inject, OnDestroy, OnInit, signal} from '@angular/core';
import { ApiService } from '../../services/api.service';
import { WebSocketService } from '../../services/websocket.service';
import {
  Event, GameEventType, MoveResult, GameOver,
  Game, GameStatus, ConfigItem, ChoiceDto
} from '../../models/models';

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
  template: `
    <h2>Game</h2>
    <p>Status: {{ statusMsg() }}</p>
    @if (api.error()) { <p style="color:red">{{ api.error() }}</p> }

    <p>
      @for (category of categories(); track category.categoryName) {
        <span>{{ category.categoryName }}</span>
      }
    </p>
  `
})
export class MainComponent implements OnInit, OnDestroy {
  readonly api = inject(ApiService);
  readonly ws = inject(WebSocketService);

  // ── Game state signals ────────────────────────────────────────────────
  gameStatus = signal<GameStatus>('WAITING')
  categories = signal<ConfigItem[]>([])

  readonly statusMsg = computed(() => {
    const g = this.gameStatus();
    if (!g) return '';
    if (g === 'WAITING') return 'Asteptam jucatori...';
    if (g === 'CONFIGURING') return 'Jocul poate incepe';
    return '';
  });

  constructor() {
    // ── Broadcast event handler ─────────────────────────────────────────
    effect(() => {
      const event = this.ws.incomingEvent();
      if (!event) return;
      this.handleGameEvent(event);
    });

    // ── Player-private event handler (Pattern D: dealt hand) ────────────
    effect(() => {
      const event = this.ws.playerEvent();
      if (!event) return;
      this.handlePlayerEvent(event);
    });
  }

  ngOnInit() {
    this.api.get<{status : boolean}>('/game').subscribe({
      next: (event) => {
        if (event.status){
          this.gameStatus.set('CONFIGURING')
        }
      }
    })
  }

  ngOnDestroy() {
    this.ws.disconnect();
  }

  // ══════════════════════════════════════════════════════════════════════
  // EVENT HANDLERS
  // ══════════════════════════════════════════════════════════════════════

  private handleGameEvent(event: Event): void {
    switch (event.type as GameEventType) {
      case "ALL_PLAYERS_JOINED":
        console.log("All players joined:", event.data);
        this.gameStatus.set('CONFIGURING')
        const payload = event.data as ConfigItem[]
        this.categories.set(payload);
        break;
    }
  }

  private handlePlayerEvent(event: Event): void {
    switch (event.type as GameEventType) {

    }
  }

}
