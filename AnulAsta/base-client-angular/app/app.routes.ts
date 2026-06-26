import { Routes } from '@angular/router';
import { Login } from './components/login/login';
import { MainComponent } from './components/main/main';
import { GamePageComponent } from './pages/game-page/game-page';
import { Rest1PageComponent } from './pages/rest1-page/rest1-page';
import { Rest2PageComponent } from './pages/rest2-page/rest2-page';

export const routes: Routes = [
    { path: 'login', component: Login },
    { path: 'main',  component: MainComponent },       // boilerplate reference
    { path: 'game',  component: GamePageComponent },    // ★ game page with all components
    { path: 'rest1', component: Rest1PageComponent },   // REST 1: player stats/history
    { path: 'rest2', component: Rest2PageComponent },   // REST 2: config CRUD
    { path: '', redirectTo: 'login', pathMatch: 'full' }
];
