import { Routes } from '@angular/router';
import { Login } from './components/login/login';
import { MainComponent } from './components/main/main';
import {HistoryViewerComponent} from './components/rest1/history-view';
import {AdminConfigComponent} from './components/rest2/admin-config';

export const routes: Routes = [
    { path: 'login', component: Login },
    { path: 'main',  component: MainComponent },
  { path: 'rest1-history', component: HistoryViewerComponent },
  { path: 'rest2-admin', component: AdminConfigComponent },
    { path: '', redirectTo: 'login', pathMatch: 'full' }
];
