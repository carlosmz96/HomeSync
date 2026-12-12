import { computed, Injectable, signal, inject } from '@angular/core';
import { catchError, finalize, map, Observable, of, tap } from 'rxjs';

import { LoginResponse } from '../models/login-response.model';
import { AuthService } from './auth.service';

@Injectable({
  providedIn: 'root',
})
export class AuthStateService {
  private readonly authService = inject(AuthService);

  private readonly _session = signal<LoginResponse | null>(null);
  private readonly _initialized = signal(false);

  readonly session = this._session.asReadonly();
  readonly isInitialized = this._initialized.asReadonly();

  readonly isAuthenticated = computed(() => this._session()?.accessToken != null);

  setSession(response: LoginResponse): void {
    this._session.set(response);
  }

  clearSession(): void {
    this._session.set(null);
  }

  restoreSession(): Observable<void> {
    return this.authService.refresh().pipe(
      tap((response) => this.setSession(response)),
      map(() => undefined),
      catchError(() => {
        this.clearSession();
        return of(undefined);
      }),
      finalize(() => this._initialized.set(true)),
    );
  }
}
