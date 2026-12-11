import { Routes } from '@angular/router';
import { MainLayoutComponent } from './core/layout/main-layout/main-layout';

export const routes: Routes = [
  {
    path: '',
    component: MainLayoutComponent,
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
