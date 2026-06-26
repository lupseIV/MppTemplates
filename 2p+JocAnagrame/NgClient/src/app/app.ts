import {Component, inject, OnDestroy, OnInit} from '@angular/core';
import {Router, RouterLink, RouterOutlet} from '@angular/router';
import {ApiService} from './services/api.service';
import {WebSocketService} from './services/websocket.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink],
  template: `
    @if (api.loggedIn()) {
      <nav style="display: flex; gap: 10px; padding: 8px 16px; background: #f5f5f5; align-items: center;">
        <a routerLink="/main" style="text-decoration: none; color: #1976d2; font-weight: bold;">Joc</a>
        <a routerLink="/details" style="text-decoration: none; color: #1976d2; font-weight: bold;">Istoric Jocuri</a>
        <span style="flex: 1;"></span>
        <span style="color: #555;">{{ api.username() }}</span>
        <button (click)="logout()" style="padding: 4px 12px;">Logout</button>
      </nav>
    }
    <router-outlet />
  `
})
export class App implements OnInit, OnDestroy {
  api = inject(ApiService);
  ws = inject(WebSocketService);
  router = inject(Router);

  ngOnInit() {
    if (this.api.loggedIn()) {
      this.ws.connect();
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
