import { Routes } from '@angular/router';
import { Login } from './components/login/login';
import { MainComponent } from './components/main/main';
import { GameDetailsComponent } from './components/game-details/game-details.component';

export const routes: Routes = [
    { path: 'login', component: Login },
    { path: 'main',  component: MainComponent },
    { path: 'details', component: GameDetailsComponent },
    { path: '', redirectTo: 'login', pathMatch: 'full' }
];
