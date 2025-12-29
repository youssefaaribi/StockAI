import { inject } from '@angular/core';
import { Router, CanActivateFn } from '@angular/router';
import { AuthService } from '../services/auth.service';
import { map, catchError } from 'rxjs/operators';
import { of } from 'rxjs';

export const authGuard: CanActivateFn = (route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (!authService.isLoggedIn()) {
    router.navigate(['/login'], { queryParams: { returnUrl: state.url } });
    return false;
  }

  if (!authService.getCurrentUser()) {
    return authService.refreshUserInfo().pipe(
      map(() => true),
      catchError(() => {
        authService.logout();
        router.navigate(['/login'], { queryParams: { returnUrl: state.url } });
        return of(false);
      })
    );
  }

  return true;
};

export const managerGuard: CanActivateFn = (route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (!authService.isLoggedIn()) {
    router.navigate(['/login'], { queryParams: { returnUrl: state.url } });
    return false;
  }

  if (!authService.getCurrentUser()) {
    return authService.refreshUserInfo().pipe(
      map((user) => {
        if (user.role === 'MANAGER' || user.role === 'ADMIN') {
          return true;
        }
        router.navigate(['/dashboard']);
        return false;
      }),
      catchError(() => {
        authService.logout();
        router.navigate(['/login'], { queryParams: { returnUrl: state.url } });
        return of(false);
      })
    );
  }

  if (!authService.isManager()) {
    router.navigate(['/dashboard']);
    return false;
  }

  return true;
};

export const adminGuard: CanActivateFn = (route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (!authService.isLoggedIn()) {
    router.navigate(['/login'], { queryParams: { returnUrl: state.url } });
    return false;
  }

  if (!authService.getCurrentUser()) {
    return authService.refreshUserInfo().pipe(
      map((user) => {
        if (user.role === 'ADMIN') {
          return true;
        }
        router.navigate(['/dashboard']);
        return false;
      }),
      catchError(() => {
        authService.logout();
        router.navigate(['/login'], { queryParams: { returnUrl: state.url } });
        return of(false);
      })
    );
  }

  if (!authService.isAdmin()) {
    router.navigate(['/dashboard']);
    return false;
  }

  return true;
};
