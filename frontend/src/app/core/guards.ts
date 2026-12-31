import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isLoggedIn() ? true : router.createUrlTree(['/login']);
};

function roleGuard(role: string): CanActivateFn {
  return () => {
    const auth = inject(AuthService);
    const router = inject(Router);
    if (!auth.isLoggedIn()) {
      return router.createUrlTree(['/login']);
    }
    return auth.hasRole(role) ? true : router.createUrlTree(['/']);
  };
}

export const sellerGuard = roleGuard('SELLER');
export const lenderGuard = roleGuard('LENDER');
export const adminGuard = roleGuard('ADMIN');
