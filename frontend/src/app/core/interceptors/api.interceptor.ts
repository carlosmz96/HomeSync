import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, switchMap, throwError } from 'rxjs';

import { API_CONFIG } from '../config/api.config';
import { CsrfService } from '../services/csrf.service';
import { TokenRefreshService } from '../services/token-refresh.service';
import { AuthStateService } from '../../features/auth/data-access/services/auth-state.service';

const CSRF_HEADER = 'X-XSRF-TOKEN';
const UNSAFE_METHODS = ['POST', 'PUT', 'PATCH', 'DELETE'];

export const apiInterceptor: HttpInterceptorFn = (req, next) => {
  const csrfService = inject(CsrfService);
  const authState = inject(AuthStateService);
  const tokenRefreshService = inject(TokenRefreshService);

  const apiUrl = new URL(API_CONFIG.baseUrl);
  const requestUrl = new URL(req.url, apiUrl.origin);

  const isApiRequest =
    requestUrl.origin === apiUrl.origin &&
    (requestUrl.pathname === apiUrl.pathname ||
      requestUrl.pathname.startsWith(`${apiUrl.pathname}/`));

  if (!isApiRequest) {
    return next(req);
  }

  const isAuthEndpoint = requestUrl.pathname.startsWith(`${apiUrl.pathname}/auth/`);

  const accessToken = authState.session()?.accessToken;

  const credentialedRequest = req.clone({
    withCredentials: true,
    ...(accessToken && !isAuthEndpoint
      ? {
          setHeaders: {
            Authorization: `Bearer ${accessToken}`,
          },
        }
      : {}),
  });

  const sendRequest = (preparedRequest: typeof credentialedRequest) =>
    next(preparedRequest).pipe(
      catchError((error: HttpErrorResponse) => {
        if (error.status !== 401 || !accessToken || isAuthEndpoint) {
          return throwError(() => error);
        }

        return tokenRefreshService.refresh().pipe(
          switchMap((response) =>
            next(
              preparedRequest.clone({
                setHeaders: {
                  Authorization: `Bearer ${response.accessToken}`,
                },
              }),
            ),
          ),
        );
      }),
    );

  if (!UNSAFE_METHODS.includes(req.method)) {
    return sendRequest(credentialedRequest);
  }

  return csrfService.initialize().pipe(
    switchMap(() => {
      const csrfToken = csrfService.getToken();

      if (!csrfToken) {
        return throwError(() => new Error('No se ha podido obtener el token CSRF.'));
      }

      return sendRequest(
        credentialedRequest.clone({
          setHeaders: {
            [CSRF_HEADER]: csrfToken,
          },
        }),
      );
    }),
  );
};
