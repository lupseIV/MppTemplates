import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { GameApiService } from '../../services/game-api.service';
import { WebSocketService } from '../../services/websocket.service';
import { StateService } from '../../services/state.service';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div style="max-width:400px;margin:80px auto;padding:24px;border:1px solid #ccc;border-radius:8px">
      <h2>Avioane — Login</h2>
      <div style="margin-bottom:12px">
        <label>Username<br>
          <input [(ngModel)]="username" style="width:100%;padding:6px;margin-top:4px" />
        </label>
      </div>
      <div style="margin-bottom:12px">
        <label>Password<br>
          <input type="password" [(ngModel)]="password" style="width:100%;padding:6px;margin-top:4px" />
        </label>
      </div>
      <button (click)="onLogin()" [disabled]="loading()"
              style="width:100%;padding:8px;background:#1976d2;color:white;border:none;border-radius:4px;cursor:pointer">
        {{ loading() ? 'Logging in...' : 'Login' }}
      </button>
      @if (error()) {
        <p style="color:red;margin-top:8px">{{ error() }}</p>
      }
    </div>
  `
})
export class LoginComponent {
  username = '';
  password = '';
  loading  = signal(false);
  error    = signal('');

  private api    = inject(GameApiService);
  private ws     = inject(WebSocketService);
  private state  = inject(StateService);
  private router = inject(Router);

  onLogin() {
    if (!this.username || !this.password) {
      this.error.set('Enter username and password');
      return;
    }
    this.loading.set(true);
    this.error.set('');

    this.api.login(this.username, this.password).subscribe({
      next: () => {
        this.state.username.set(this.username);
        this.ws.connect(this.username, () => {
          this.loading.set(false);
          this.router.navigate(['/game']);
        });
      },
      error: () => {
        this.loading.set(false);
        this.error.set('Invalid username or password');
      }
    });
  }
}
