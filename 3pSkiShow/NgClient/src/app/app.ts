import { Component, inject, OnDestroy, OnInit } from '@angular/core';
import { Router, RouterOutlet } from '@angular/router';
import { ApiService } from './services/api.service';
import { WebSocketService } from './services/websocket.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  template: `
    @if (api.loggedIn()) {
      <button (click)="logout()">Logout</button>
    }
    <router-outlet />
  `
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
