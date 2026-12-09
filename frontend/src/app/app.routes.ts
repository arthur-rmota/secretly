import { Routes } from '@angular/router';
import { authGuard } from './features/auth/guards/auth.guard';
import { guestGuard } from './features/auth/guards/guest.guard';

export const routes: Routes = [
  {
    path: '',
    redirectTo: 'eventos',
    pathMatch: 'full',
  },
  {
    path: 'cadastro',
    title: 'Criar conta | Secretly',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/pages/register/register').then((m) => m.Register),
  },
  {
    path: 'login',
    title: 'Entrar | Secretly',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/pages/login/login').then((m) => m.Login),
  },
  {
    path: 'eventos',
    title: 'Meus eventos | Secretly',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/events/pages/event-list/event-list').then((m) => m.EventList),
  },
  {
    path: 'recuperar-senha',
    title: 'Recuperar senha | Secretly',
    loadComponent: () =>
      import('./features/auth/pages/forgot-password/forgot-password').then((m) => m.ForgotPassword),
  },
  {
    path: 'redefinir-senha',
    title: 'Redefinir senha | Secretly',
    loadComponent: () =>
      import('./features/auth/pages/reset-password/reset-password').then((m) => m.ResetPassword),
  },
  {
    path: 'eventos/novo',
    title: 'Criar evento | Secretly',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/events/pages/event-create/event-create').then((m) => m.EventCreate),
  },
  {
    path: 'eventos/:id',
    title: 'Detalhes do evento | Secretly',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/events/pages/event-details/event-details').then((m) => m.EventDetails),
  },
  {
    path: 'eventos/:id/editar',
    title: 'Editar evento | Secretly',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/events/pages/event-edit/event-edit').then((m) => m.EventEdit),
  },
  {
    path: 'convite/:inviteCode',
    title: 'Você foi convidado! | Secretly',
    loadComponent: () =>
      import('./features/events/pages/public-invite/public-invite').then((m) => m.PublicInvite),
  },
  {
    path: 'participacao/:inviteCode',
    title: 'Meu amigo secreto | Secretly',
    loadComponent: () =>
      import('./features/participant/pages/guest-dashboard/guest-dashboard').then(
        (m) => m.GuestDashboard,
      ),
  },
  {
    path: 'acesso/:token',
    title: 'Recuperar acesso | Secretly',
    loadComponent: () =>
      import('./features/participant/pages/guest-access/guest-access').then((m) => m.GuestAccess),
  },
];
