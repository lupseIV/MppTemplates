import { Routes } from '@angular/router';
import {Login} from "./components/login/login";
import {GradingComponent} from "./components/grading-component/grading-component";

// TODO: add your exam routes here, e.g.:
//
// import { LoginComponent }    from './components/login/login.component';
// import { GameComponent }     from './components/game/game.component';
// import { ClassamentComponent } from './components/classament/classament.component';
//
// export const routes: Routes = [
//   { path: 'login',     component: LoginComponent },
//   { path: 'game',      component: GameComponent },
//   { path: 'clasament', component: ClassamentComponent },
//   { path: '', redirectTo: 'login', pathMatch: 'full' }
// ];

export const routes: Routes = [
    { path: 'login',     component: Login },
    { path: '', redirectTo: 'login', pathMatch: 'full' },
    { path: 'grading', component: GradingComponent}
];
