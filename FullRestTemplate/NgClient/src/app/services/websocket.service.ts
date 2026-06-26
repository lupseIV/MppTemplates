import { Injectable, signal } from '@angular/core';
import { Client, IMessage, StompSubscription } from '@stomp/stompjs';
import SockJS from 'sockjs-client';

/**
 * STOMP-over-WebSocket service with JWT cookie authentication.
 *
 * ── HOW AUTH WORKS ────────────────────────────────────────────────────────────
 *
 *   The JWT is stored in an HTTP-only cookie set by /api/auth/login.
 *   SockJS sends this cookie automatically during the WebSocket handshake.
 *   The server's HandshakeInterceptor validates the JWT and sets the Principal.
 *
 *   → No STOMP "login" header needed
 *   → No token storage in localStorage/sessionStorage
 *   → No Authorization header to manage
 *
 * ── QUICK START ───────────────────────────────────────────────────────────────
 *
 *   // After successful apiService.login():
 *   private ws = inject(WebSocketService);
 *
 *   connectAndSubscribe() {
 *     this.ws.connect(() => {
 *       this.ws.subscribe('/topic/clasament', data => this.clasament.set(data));
 *       this.ws.subscribe('/user/queue/notify', data => this.message.set(data));
 *     });
 *   }
 *
 *   // Send an action (username is known server-side from the Principal):
 *   this.ws.send('action', { type: 'SUBMIT', value: '42' });
 *
 *   // On logout / component destroy:
 *   this.ws.disconnect();
 *
 * ── TOPIC CONVENTIONS ────────────────────────────────────────────────────────
 *
 *   /topic/clasament      → broadcast leaderboard (server: broadcast("clasament", ...))
 *   /topic/game-start     → broadcast game start  (server: broadcast("game-start", ...))
 *   /topic/updates        → broadcast updates      (server: broadcast("updates", ...))
 *   /user/queue/notify    → personal message       (server: sendToUser(u, "notify", ...))
 *   /user/queue/error     → personal error         (server: sendToUser(u, "error", ...))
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
   * The JWT cookie is sent automatically by SockJS — no credentials to pass.
   *
   * @param onConnect Called once the STOMP session is fully established.
   *                  Subscribe to topics inside this callback.
   */
  connect(onConnect: () => void): void {
    this.client = new Client({
      // SockJS provides fallback for browsers without native WebSocket
      // transportOptions enables withCredentials so the JWT cookie is sent
      webSocketFactory: () => new SockJS(this.serverUrl, null, {
        transports: ['websocket', 'xhr-streaming', 'xhr-polling'],
      }) as WebSocket,

      // No connectHeaders needed — auth comes from the HTTP-only cookie
      // The server reads the JWT from the cookie during the HTTP handshake

      // Heartbeat keeps the connection alive through firewalls / proxies
      heartbeatIncoming: 25000,
      heartbeatOutgoing: 25000,

      reconnectDelay: 5000, // auto-reconnect after 5s if connection drops

      onConnect: () => {
        this.connected.set(true);
        this.error.set(null);
        onConnect();
      },

      onDisconnect: () => {
        this.connected.set(false);
      },

      onStompError: (frame) => {
        const msg = frame.headers['message'] ?? 'STOMP error';
        this.error.set(msg);
        console.error('[WebSocketService] STOMP error:', frame);
      },
    });

    this.client.activate();
  }

  /**
   * Subscribe to a topic or queue.
   * Call this INSIDE the onConnect callback.
   *
   * @param destination Full destination path, e.g.:
   *   '/topic/clasament'     → broadcast from server
   *   '/user/queue/notify'   → personal message from server
   * @param callback    Called with the parsed JSON body on each message.
   * @returns StompSubscription — call .unsubscribe() in ngOnDestroy if needed.
   */
  subscribe<T = unknown>(destination: string, callback: (data: T) => void): StompSubscription {
    return this.client.subscribe(destination, (msg: IMessage) => {
      try {
        callback(JSON.parse(msg.body) as T);
      } catch {
        console.warn('[WebSocketService] Non-JSON message on', destination, msg.body);
      }
    });
  }

  /**
   * Send a message to the server's @MessageMapping handler.
   *
   * @param action  Appended to /app/ — must match @MessageMapping("action") in WebSocketController.
   * @param body    Any serializable object — Spring receives it as Map<String,Object>.
   *
   * Note: the server knows WHO sent this from the Principal (set during handshake from JWT).
   * You can still include a username field if your game logic needs it in the payload.
   *
   * Examples:
   *   this.ws.send('action', { type: 'JOIN' });
   *   this.ws.send('action', { type: 'SUBMIT', value: '42' });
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
