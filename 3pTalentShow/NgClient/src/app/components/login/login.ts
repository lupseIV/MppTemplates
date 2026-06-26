import {Component, inject} from '@angular/core';
import {FormsModule} from "@angular/forms";
import {ApiService} from "../../services/api.service";
import {WebSocketService} from "../../services/websocket.service";
import {Router} from "@angular/router";

@Component({
  selector: 'app-login',
  imports: [FormsModule],
  templateUrl: './login.html',
  styleUrl: './login.css',
})
export class Login {
  api = inject(ApiService);
  ws = inject(WebSocketService);
  router = inject(Router);
  username = ''; password = '';

  onLogin() {
    this.api.login({ username : this.username,
                  password: this.password}).subscribe(() => {
      // Cookie is set — connect WebSocket (cookie sent automatically)
      // this.ws.connect(() => {
      //   this.ws.subscribe('/topic/clasament', data => console.log('clasament', data));
      //   this.ws.subscribe('/user/queue/notify', data => console.log('notify', data));
      //   this.ws.send('action', { type: 'JOIN' });
      // });
      this.router.navigate(['/grading']);
    });
  }
}