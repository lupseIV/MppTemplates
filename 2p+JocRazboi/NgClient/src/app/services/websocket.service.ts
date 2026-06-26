import { Injectable, signal } from '@angular/core';
import { Client, IMessage } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import { Event } from '../models/models';

/**
 * Broadcast-only WebSocket service.
 * Subscribes to /topic/updates and exposes incoming events as a signal.
 *
 * Usage:
 *   ws.connect();                              // after login
 *   effect(() => {
 *     const event = ws.incomingEvent();
 *     if (!event) return;
 *     // handle CREATED / UPDATED / DELETED
 *   });
 *   ws.disconnect();                           // on logout / destroy
 */
@Injectable({ providedIn: 'root' })
export class WebSocketService {

  private readonly serverUrl = 'http://localhost:8080/ws';
  private client!: Client;

  readonly connected = signal(false);
  readonly incomingEvent = signal<Event | null>(null);

  connect(): void {
    if (this.client && this.connected()) {
      console.log('[WS] Already connected, skipping...');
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

        // Single subscription — all events come through here
        this.client.subscribe('/topic/updates', (msg: IMessage) => {
          try {
            this.incomingEvent.set(JSON.parse(msg.body) as Event);
          } catch {
            console.warn('[WS] Non-JSON message:', msg.body);
          }
        });
      },

      onDisconnect: () => this.connected.set(false),

      onStompError: (frame) => {
        console.error('[WS] STOMP error:', frame);
      },
    });

    this.client.activate();
  }

  disconnect(): void {
    this.client?.deactivate();
    this.connected.set(false);
    this.incomingEvent.set(null);

  }
}
