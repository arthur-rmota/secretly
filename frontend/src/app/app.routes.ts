import { Routes } from '@angular/router';
import { authGuard } from './features/auth/guards/auth.guard';

export const routes: Routes = [
  {
    path: 'cadastro',
    title: 'Criar conta | Secretly',
    loadComponent: () => import('./features/auth/pages/register/register').then((m) => m.Register),
  },
  {
    path: 'login',
    title: 'Entrar | Secretly',
    loadComponent: () => import('./features/auth/pages/login/login').then((m) => m.Login),
  },
  {
    path: 'eventos',
    title: 'Meus eventos | Secretly',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/events/pages/event-list/event-list').then((m) => m.EventList),
  },
];
