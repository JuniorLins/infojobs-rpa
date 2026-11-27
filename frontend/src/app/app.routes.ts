import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth-guard';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'login' },
  {
    path: 'login',
    title: 'Entrar | InfoJobs RPA',
    loadComponent: () => import('./features/login/login').then((m) => m.Login),
  },
  {
    path: 'dashboard',
    title: 'Painel | InfoJobs RPA',
    canActivate: [authGuard],
    loadComponent: () => import('./features/dashboard/dashboard').then((m) => m.Dashboard),
  },
  {
    path: 'vagas',
    title: 'Vagas | InfoJobs RPA',
    canActivate: [authGuard],
    loadComponent: () => import('./features/vagas/vagas').then((m) => m.Vagas),
  },
  { path: '**', redirectTo: 'login' },
];
