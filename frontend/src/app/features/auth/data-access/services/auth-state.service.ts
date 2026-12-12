import { computed, Injectable, signal } from '@angular/core';
import { LoginResponse } from '../models/login-response.model';

@Injectable({
  providedIn: 'root',
})
export class AuthStateService {
  private readonly _session = signal<LoginResponse | null>(null);

  readonly session = this._session.asReadonly();

  readonly isAuthenticated = computed(() => this._session()?.accessToken != null);

  setSession(response: LoginResponse): void {
    this._session.set(response);
  }

  clearSession(): void {
    this._session.set(null);
  }
}
