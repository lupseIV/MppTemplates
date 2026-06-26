import {Component, inject, OnDestroy} from '@angular/core';
import {Router, RouterOutlet} from '@angular/router';
import {ApiService} from './services/api.service';
import {WebSocketService} from './services/websocket.service';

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
export class App implements OnDestroy {
  api = inject(ApiService);
  ws = inject(WebSocketService);
  router = inject(Router);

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
