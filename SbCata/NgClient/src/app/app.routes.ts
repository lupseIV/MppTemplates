import { Routes } from '@angular/router';
import { Login } from './components/login/login';
import { MainComponent } from './components/main/main';

export const routes: Routes = [
    { path: 'login', component: Login },
    { path: 'main',  component: MainComponent },
    { path: '', redirectTo: 'login', pathMatch: 'full' }
];
