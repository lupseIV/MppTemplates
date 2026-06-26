import { Routes } from '@angular/router';
import { LoginComponent }   from './components/login/login.component';
import { GameComponent }    from './components/game/game.component';
import { HistoryComponent } from './components/history/history.component';

export const routes: Routes = [
  { path: 'login',   component: LoginComponent },
  { path: 'game',    component: GameComponent },
  { path: 'history', component: HistoryComponent },
  { path: '', redirectTo: 'login', pathMatch: 'full' }
];
