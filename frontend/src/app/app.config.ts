import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';

import { provideRouter } from '@angular/router';
import { provideHttpClient, withInterceptors } from '@angular/common/http';

import Aura from '@primeuix/themes/aura';
import { definePreset } from '@primeuix/themes';
import { providePrimeNG } from 'primeng/config';

import { routes } from './app.routes';
import { apiInterceptor } from './core/interceptors/api.interceptor';
import { AuthStateService } from './features/auth/data-access/services/auth-state.service';

const HomeSyncPreset = definePreset(Aura, {
  semantic: {
    primary: {
      50: '#edf2ed',
      100: '#dce7dc',
      200: '#c1d3c2',
      300: '#a0bba2',
      400: '#7f9f82',
      500: '#638568',
      600: '#49664f',
      700: '#3d5843',
      800: '#324837',
      900: '#293b2e',
      950: '#17251b',
    },
    colorScheme: {
      light: {
        primary: {
          color: '{primary.600}',
          contrastColor: '#ffffff',
          hoverColor: '{primary.700}',
          activeColor: '{primary.800}',
        },
        highlight: {
          background: '{primary.50}',
          focusBackground: '{primary.100}',
          color: '{primary.700}',
          focusColor: '{primary.800}',
        },
      },
    },
  },
});

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),

    provideHttpClient(withInterceptors([apiInterceptor])),

    provideAppInitializer(() => {
      const authState = inject(AuthStateService);
      return authState.restoreSession();
    }),

    providePrimeNG({
      theme: {
        preset: HomeSyncPreset,
        options: {
          darkModeSelector: '.homesync-dark',
        },
      },
      ripple: true,
    }),
  ],
};
