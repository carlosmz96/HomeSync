import { Injectable, inject } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, finalize, shareReplay, tap } from 'rxjs';

import { LoginResponse } from '../../features/auth/data-access/models/login-response.model';
import { AuthService } from '../../features/auth/data-access/services/auth.service';
import { AuthStateService } from '../../features/auth/data-access/services/auth-state.service';

@Injectable({
  providedIn: 'root',
})
export class TokenRefreshService {
  private readonly authService = inject(AuthService);
  private readonly authState = inject(AuthStateService);
  private readonly router = inject(Router);

  private refreshInProgress$: Observable<LoginResponse> | null = null;

  refresh(): Observable<LoginResponse> {
    if (!this.refreshInProgress$) {
      this.refreshInProgress$ = this.authService.refresh().pipe(
        tap({
          next: (response) => this.authState.setSession(response),
          error: () => {
            this.authState.clearSession();
            void this.router.navigate(['/login']);
          },
        }),
        finalize(() => {
          this.refreshInProgress$ = null;
        }),
        shareReplay({
          bufferSize: 1,
          refCount: false,
        }),
      );
    }

    return this.refreshInProgress$;
  }
}
