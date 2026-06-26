import { Component, inject, OnDestroy, OnInit } from '@angular/core';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { ApiService } from './services/api.service';
import { WebSocketService } from './services/websocket.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink],
  template: `
    @if (api.loggedIn()) {
      <nav class="top-nav">
        <a routerLink="/game">Game</a>
        <a routerLink="/rest1">Stats</a>
        <a routerLink="/rest2">Config</a>
        <button (click)="logout()">Logout</button>
      </nav>
    }
    <router-outlet />
  `,
  styles: [`
    .top-nav {
      display: flex; gap: 12px; padding: 8px 16px;
      background: #f5f5f5; border-bottom: 1px solid #e0e0e0;
      align-items: center; font-family: sans-serif;
    }
    .top-nav a {
      color: #1976d2; text-decoration: none; padding: 4px 8px;
      border-radius: 4px;
    }
    .top-nav a:hover { background: #e3f2fd; }
    .top-nav button {
      margin-left: auto; padding: 4px 12px;
      background: #fff; border: 1px solid #ccc; border-radius: 4px; cursor: pointer;
    }
  `]
})
export class App implements OnInit, OnDestroy {
  api = inject(ApiService);
  ws = inject(WebSocketService);
  router = inject(Router);

  ngOnInit() {
    // Reconnect WebSocket on page refresh if already logged in
    if (this.api.loggedIn()) {
      this.ws.connect(this.api.username());
    }
  }

  logout() {
    this.api.logout().subscribe(() => {
      this.ws.disconnect();
      this.router.navigate(['/login']);
    });
  }

  ngOnDestroy() {
    this.ws.disconnect();
  }
}
