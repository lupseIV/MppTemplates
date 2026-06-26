import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../services/api.service';
import { WebSocketService } from '../../services/websocket.service';
import { Router } from '@angular/router';

@Component({
  selector: 'app-login',
  imports: [FormsModule],
  template: `
    <div class="login-container">
      <h2>Login</h2>
      <form (ngSubmit)="onLogin()">
        <input [(ngModel)]="username" name="u" placeholder="Username" required />
<!--        <input [(ngModel)]="password" name="p" type="password" placeholder="Password" required />-->
        <button type="submit" [disabled]="api.loading()">Login</button>
        @if (api.error()) { <p style="color:red">{{ api.error() }}</p> }
      </form>
    </div>
  `,
  styles: `
    .login-container { max-width: 300px; margin: 100px auto; }
    input { display: block; width: 100%; margin: 8px 0; padding: 8px; box-sizing: border-box; }
    button { width: 100%; padding: 10px; margin-top: 8px; }
  `
})
export class Login {
  api = inject(ApiService);
  ws = inject(WebSocketService);
  router = inject(Router);
  username = '';
  password = '';

  onLogin() {
    this.api.login({ username: this.username, password: this.password }).subscribe(() => {
      this.ws.connect(this.username);  // subscribe to broadcast + player-private topic
      this.router.navigate(['/main']);
    });
  }
}
