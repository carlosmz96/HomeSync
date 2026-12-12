import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { switchMap, throwError } from 'rxjs';

import { API_CONFIG } from '../config/api.config';
import { CsrfService } from '../services/csrf.service';

const CSRF_HEADER = 'X-XSRF-TOKEN';
const UNSAFE_METHODS = ['POST', 'PUT', 'PATCH', 'DELETE'];

export const apiInterceptor: HttpInterceptorFn = (req, next) => {
  const csrfService = inject(CsrfService);

  const apiUrl = new URL(API_CONFIG.baseUrl);
  const requestUrl = new URL(req.url, apiUrl.origin);

  const isApiRequest =
    requestUrl.origin === apiUrl.origin &&
    (requestUrl.pathname === apiUrl.pathname ||
      requestUrl.pathname.startsWith(`${apiUrl.pathname}/`));

  if (!isApiRequest) {
    return next(req);
  }

  // Todas las peticiones a nuestra API pueden necesitar cookies.
  const credentialedRequest = req.clone({
    withCredentials: true,
  });

  // Los métodos seguros no necesitan cabecera CSRF.
  if (!UNSAFE_METHODS.includes(req.method)) {
    return next(credentialedRequest);
  }

  // Inicializamos CSRF antes de ejecutar la operación.
  return csrfService.initialize().pipe(
    switchMap(() => {
      const csrfToken = csrfService.getToken();

      if (!csrfToken) {
        return throwError(() => new Error('No se ha podido obtener el token CSRF.'));
      }

      return next(
        credentialedRequest.clone({
          setHeaders: {
            [CSRF_HEADER]: csrfToken,
          },
        }),
      );
    }),
  );
};
