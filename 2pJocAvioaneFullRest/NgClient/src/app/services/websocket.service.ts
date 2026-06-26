import { Injectable, signal } from '@angular/core';
import { Client, IMessage } from '@stomp/stompjs';
import SockJS from 'sockjs-client';

/**
 * STOMP-over-WebSocket service.
 * Wraps @stomp/stompjs for use in Angular 21 standalone components.
 *
 * ── QUICK START ───────────────────────────────────────────────────────────────
 *
 *   // In your login component:
 *   private ws = inject(WebSocketService);
 *
 *   onLogin(username: string) {
 *     this.ws.connect(username, () => {
 *       // Connected — subscribe to topics
 *       this.ws.subscribe('/topic/clasament', data => this.clasament.set(data));
 *       this.ws.subscribe('/user/queue/notify', data => this.message.set(data.msg));
 *     });
 *   }
 *
 *   // Send an action:
 *   this.ws.send('action', { type: 'SUBMIT', username: this.username, value: '42' });
 *
 *   // On logout / component destroy:
 *   this.ws.disconnect();
 *
 * ── TOPIC CONVENTIONS ────────────────────────────────────────────────────────
 *
 *   /topic/clasament      → broadcast leaderboard (server: broadcast("clasament", ...))
 *   /topic/game-state     → broadcast game state  (server: broadcast("game-state", ...))
 *   /topic/players        → broadcast player list (server: broadcast("players", ...))
 *   /user/queue/notify    → personal message      (server: sendToUser(u, "notify", ...))
 *   /user/queue/error     → personal error        (server: sendToUser(u, "error", ...))
 *
 * ── DATA SHAPE ───────────────────────────────────────────────────────────────
 *
 *   Messages arrive as parsed JSON objects — whatever the server sent.
 *   Subscribe callbacks receive `any` typed data — cast to your DTO in the component.
 */
@Injectable({ providedIn: 'root' })
export class WebSocketService {

  private readonly serverUrl = 'http://localhost:8080/ws';

  private client!: Client;

  /** True while the STOMP connection is active */
  readonly connected = signal(false);

  /** Last error message, if any */
  readonly error = signal<string | null>(null);

  /**
   * Connect to the WebSocket server.
   *
   * @param username  Sent as STOMP "login" header — used by server for user-targeted messages.
   *                  Must match the username the server uses in sendToUser().
   * @param onConnect Called once the STOMP session is fully established.
   *                  Subscribe to topics inside this callback.
   */
  // Pending subscriptions queued before the STOMP session is ready
  private pendingSubs: Array<{ destination: string; callback: (data: unknown) => void }> = [];

  connect(username: string, onConnect: () => void): void {
    this.client = new Client({
      webSocketFactory: () => new SockJS(this.serverUrl) as WebSocket,
      connectHeaders: { login: username },
      heartbeatIncoming: 25000,
      heartbeatOutgoing: 25000,
      reconnectDelay: 5000,

      onConnect: () => {
        this.connected.set(true);
        this.error.set(null);
        // Flush any subscriptions that were registered before connect completed
        for (const s of this.pendingSubs) {
          this.client.subscribe(s.destination, (msg: IMessage) => {
            try { s.callback(JSON.parse(msg.body)); }
            catch { console.warn('[WebSocketService] Non-JSON on', s.destination); }
          });
        }
        this.pendingSubs = [];
        onConnect();
      },

      onDisconnect: () => { this.connected.set(false); },

      onStompError: (frame) => {
        const msg = frame.headers['message'] ?? 'STOMP error';
        this.error.set(msg);
        console.error('[WebSocketService] STOMP error:', frame);
      },
    });

    this.client.activate();
  }

  /**
   * Subscribe to a destination. Safe to call before or after connect —
   * if the STOMP session isn't ready yet the subscription is queued and
   * replayed automatically once connected.
   */
  subscribe<T = unknown>(destination: string, callback: (data: T) => void): void {
    const handler = (msg: IMessage) => {
      try { callback(JSON.parse(msg.body) as T); }
      catch { console.warn('[WebSocketService] Non-JSON on', destination); }
    };

    if (this.client?.connected) {
      this.client.subscribe(destination, handler);
    } else {
      this.pendingSubs.push({ destination, callback: callback as (d: unknown) => void });
    }
  }

  /**
   * Send a message to the server's @MessageMapping handler.
   *
   * @param action  Appended to /app/ — must match @MessageMapping("action") in WebSocketController.
   *                Use "action" for the default handler.
   * @param body    Any serializable object — Spring receives it as Map<String,Object>.
   *
   * Examples:
   *   this.ws.send('action', { type: 'JOIN',   username: 'alice' });
   *   this.ws.send('action', { type: 'SUBMIT', username: 'alice', value: '42' });
   */
  send(action: string, body: object): void {
    if (!this.client?.connected) {
      console.warn('[WebSocketService] Cannot send — not connected');
      return;
    }
    this.client.publish({
      destination: `/app/${action}`,
      body: JSON.stringify(body),
    });
  }

  /** Disconnect cleanly. Call in ngOnDestroy or on logout. */
  disconnect(): void {
    this.client?.deactivate();
    this.connected.set(false);
  }
}
