import {Component, inject, OnDestroy} from '@angular/core';
import {Router, RouterOutlet} from '@angular/router';
import {ApiService} from './services/api.service';
import {WebSocketService} from './services/websocket.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App implements OnDestroy {
  apiService = inject(ApiService);
  wsService = inject(WebSocketService);
  router = inject(Router);

  isLoggedIn() {
    return this.apiService.loggedIn();
  }

  logout() {
    this.apiService.logout().subscribe(() => {
      this.wsService.disconnect();
      this.router.navigate(['/login']);
    });
  }

  ngOnDestroy() {
    this.wsService.disconnect();
  }
}
