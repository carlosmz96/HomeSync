import { Routes } from '@angular/router';

import { authGuard } from './core/guards/auth.guard';
import { guestGuard } from './core/guards/guest.guard';
import { householdGuard } from './core/guards/household.guard';
import { MainLayoutComponent } from './core/layout/main-layout/main-layout';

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
    path: 'aceptar-invitacion',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/households/pages/accept-invitation/accept-invitation').then(
        (m) => m.AcceptInvitationComponent,
      ),
  },
  {
    path: '',
    component: MainLayoutComponent,
    canActivate: [authGuard],
    children: [
      {
        path: '',
        redirectTo: 'hogares',
        pathMatch: 'full',
      },
      {
        path: 'hogares',
        loadComponent: () =>
          import('./features/households/pages/households/households').then(
            (m) => m.HouseholdsComponent,
          ),
      },
      {
        path: 'hogares/:id',
        loadComponent: () =>
          import('./features/households/pages/household-detail/household-detail').then(
            (m) => m.HouseholdDetailComponent,
          ),
      },
      {
        path: '',
        canActivateChild: [householdGuard],
        children: [
          {
            path: 'inicio',
            loadComponent: () =>
              import('./features/dashboard/pages/dashboard/dashboard').then(
                (m) => m.DashboardComponent,
              ),
          },
          {
            path: 'tareas/archivadas',
            loadComponent: () =>
              import('./features/tasks/pages/archived-tasks/archived-tasks').then(
                (m) => m.ArchivedTasksComponent,
              ),
          },
          {
            path: 'tareas',
            loadComponent: () =>
              import('./features/tasks/pages/tasks/tasks').then((m) => m.TasksComponent),
          },
          {
            path: 'compras',
            loadComponent: () =>
              import('./features/shopping/pages/shopping/shopping').then(
                (m) => m.ShoppingComponent,
              ),
          },
          {
            path: 'agenda',
            loadComponent: () =>
              import('./features/agenda/pages/agenda/agenda').then((m) => m.AgendaComponent),
          },
        ],
      },
    ],
  },
  {
    path: '**',
    redirectTo: 'hogares',
  },
];
