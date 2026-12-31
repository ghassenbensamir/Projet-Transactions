import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, switchMap, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/**
 * Adds the in-memory access token and transparently retries once after a 401 by rotating the
 * HttpOnly refresh cookie. The access token is never written to localStorage.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const token = auth.token();
  const isAuthRequest = request.url.includes('/api/auth/');
  const authorized =
    token && !isAuthRequest
      ? request.clone({ setHeaders: { Authorization: 'Bearer ' + token } })
      : request;

  return next(authorized).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401 && !isAuthRequest) {
        return auth.refresh().pipe(
          switchMap((response) =>
            next(
              request.clone({
                setHeaders: { Authorization: 'Bearer ' + response.accessToken },
              }),
            ),
          ),
          catchError((refreshError) => {
            auth.clearSession();
            return throwError(() => refreshError);
          }),
        );
      }
      return throwError(() => error);
    }),
  );
};

