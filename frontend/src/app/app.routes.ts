import { Routes } from '@angular/router';
import { MainLayoutComponent } from './core/layout/main-layout/main-layout';
import { guestGuard } from './core/guards/guest.guard';
import { authGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  {
    path: 'login',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/pages/login/login').then((m) => m.LoginComponent),
  },
  {
    path: 'registro',
    canActivate: [guestGuard],
    loadComponent: () =>
      import('./features/auth/pages/register/register').then((m) => m.RegisterComponent),
  },
  {
    path: 'verify-email',
    loadComponent: () =>
      import('./features/auth/pages/verify-email/verify-email').then((m) => m.VerifyEmailComponent),
  },
  {
    path: '',
    component: MainLayoutComponent,
    canActivate: [authGuard],
    children: [
      {
        path: '',
        redirectTo: 'inicio',
        pathMatch: 'full',
      },
      {
        path: 'inicio',
        loadComponent: () =>
          import('./features/dashboard/pages/inicio/inicio').then((m) => m.InicioComponent),
      },
      {
        path: 'tareas',
        loadComponent: () =>
          import('./features/tareas/pages/tareas/tareas').then((m) => m.TareasComponent),
      },
      {
        path: 'compras',
        loadComponent: () =>
          import('./features/compras/pages/compras/compras').then((m) => m.ComprasComponent),
      },
      {
        path: 'agenda',
        loadComponent: () =>
          import('./features/agenda/pages/agenda/agenda').then((m) => m.AgendaComponent),
      },
    ],
  },
  {
    path: '**',
    redirectTo: 'inicio',
  },
];
