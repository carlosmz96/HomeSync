import { DOCUMENT } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, finalize, of, shareReplay } from 'rxjs';

import { API_CONFIG } from '../config/api.config';

@Injectable({
  providedIn: 'root',
})
export class CsrfService {
  private readonly http = inject(HttpClient);
  private readonly document = inject(DOCUMENT);

  private readonly csrfUrl = `${API_CONFIG.baseUrl}/auth/csrf`;

  private initialization$?: Observable<void>;

  initialize(): Observable<void> {
    // Si ya tenemos cookie, no necesitamos solicitar otro token.
    if (this.getToken()) {
      return of(undefined);
    }

    // Reutilizamos la petición si hay varias operaciones simultáneas.
    if (!this.initialization$) {
      this.initialization$ = this.http.get<void>(this.csrfUrl).pipe(
        finalize(() => {
          this.initialization$ = undefined;
        }),
        shareReplay({
          bufferSize: 1,
          refCount: false,
        }),
      );
    }

    return this.initialization$;
  }

  getToken(): string | null {
    const cookie = this.document.cookie.split('; ').find((item) => item.startsWith('XSRF-TOKEN='));

    if (!cookie) {
      return null;
    }

    return decodeURIComponent(cookie.substring('XSRF-TOKEN='.length));
  }
}
