import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: 'cadastro',
    title: 'Criar conta | Secretly',
    loadComponent: () =>
      import('./features/auth/pages/register/register')
        .then(m => m.Register),
  },
];