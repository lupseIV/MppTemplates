import { Injectable, signal } from '@angular/core';
import { Client, IMessage, StompSubscription } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import { Event } from '../models/models';

/**
 * WebSocket service with broadcast + player-private subscriptions.
 *
 * Subscribes to:
 *   /topic/updates          → broadcast events (all players see these)
 *   /topic/updates/{alias}  → private events (dealt hand, private info)
 *
 * Usage:
 *   ws.connect('playerAlias');              // after login — subscribes to both topics
 *   effect(() => {
 *     const event = ws.incomingEvent();     // broadcast events
 *     if (!event) return;
 *     // handle GAME_STARTED / MOVE_MADE / GAME_OVER etc.
 *   });
 *   effect(() => {
 *     const event = ws.playerEvent();       // private events (HAND_DEALT etc.)
 *     if (!event) return;
 *   });
 *   ws.disconnect();                        // on logout / destroy
 *
 * Reconnect:
 *   On page refresh, call ws.connect(alias) in App.ngOnInit() if already logged in.
 *   The STOMP client has built-in reconnectDelay for dropped connections.
 */
@Injectable({ providedIn: 'root' })
export class WebSocketService {

  private readonly serverUrl = 'http://localhost:8080/ws';
  private client!: Client;

  // Subscription handles for cleanup
  private broadcastSub: StompSubscription | null = null;
  private playerSub: StompSubscription | null = null;
  private playerAlias: string | null = null;

  readonly connected = signal(false);
  readonly incomingEvent = signal<Event | null>(null);
  readonly playerEvent = signal<Event | null>(null);

  /**
   * Connect and subscribe to broadcast + player-private topics.
   * Safe to call multiple times — skips if already connected.
   *
   * @param alias  player username — used for /topic/updates/{alias} subscription.
   *               Pass null to skip player-private subscription.
   */
  connect(alias: string | null = null): void {
    this.playerAlias = alias;

    if (this.client && this.connected()) {
      // Already connected — just ensure player subscription is active
      if (alias && !this.playerSub) {
        this.subscribeToPlayer(alias);
      }
      return;
    }

    this.client = new Client({
      webSocketFactory: () => new SockJS(this.serverUrl, null, {
        transports: ['websocket', 'xhr-streaming', 'xhr-polling'],
      }) as WebSocket,

      heartbeatIncoming: 25000,
      heartbeatOutgoing: 25000,
      reconnectDelay: 5000,

      onConnect: () => {
        this.connected.set(true);

        // Broadcast subscription — all game events
        this.broadcastSub = this.client.subscribe('/topic/updates', (msg: IMessage) => {
          try {
            this.incomingEvent.set(JSON.parse(msg.body) as Event);
          } catch {
            console.warn('[WS] Non-JSON broadcast:', msg.body);
          }
        });

        // Player-private subscription (if alias provided)
        if (this.playerAlias) {
          this.subscribeToPlayer(this.playerAlias);
        }
      },

      onDisconnect: () => {
        this.connected.set(false);
        this.broadcastSub = null;
        this.playerSub = null;
      },

      onStompError: (frame) => {
        console.error('[WS] STOMP error:', frame);
      },
    });

    this.client.activate();
  }

  /**
   * Subscribe to /topic/updates/{alias} for private events.
   * Unsubscribes from any previous player subscription first.
   */
  private subscribeToPlayer(alias: string): void {
    // Clean up previous subscription if switching players
    this.playerSub?.unsubscribe();

    this.playerSub = this.client.subscribe(`/topic/updates/${alias}`, (msg: IMessage) => {
      try {
        this.playerEvent.set(JSON.parse(msg.body) as Event);
      } catch {
        console.warn('[WS] Non-JSON player message:', msg.body);
      }
    });
  }

  /**
   * Disconnect and clean up all subscriptions.
   */
  disconnect(): void {
    this.broadcastSub?.unsubscribe();
    this.playerSub?.unsubscribe();
    this.broadcastSub = null;
    this.playerSub = null;
    this.playerAlias = null;
    this.client?.deactivate();
    this.connected.set(false);
    this.incomingEvent.set(null);
    this.playerEvent.set(null);
  }
}
