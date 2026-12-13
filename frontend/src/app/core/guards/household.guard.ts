import { inject } from '@angular/core';
import { toObservable } from '@angular/core/rxjs-interop';
import { CanActivateChildFn, Router } from '@angular/router';
import { filter, map, take } from 'rxjs';

import { HouseholdService } from '../../features/households/data-access/services/household.service';

export const householdGuard: CanActivateChildFn = (childRoute) => {
  const householdService = inject(HouseholdService);
  const router = inject(Router);

  return toObservable(householdService.householdsLoaded).pipe(
    filter((loaded) => loaded),
    take(1),
    map(() => {
      const hasSelectedHousehold = householdService.selectedHousehold() !== null;

      // La pantalla de selección debe ser accesible sin hogar activo.
      if (childRoute.routeConfig?.path === 'seleccionar-hogar') {
        return hasSelectedHousehold ? router.createUrlTree(['/inicio']) : true;
      }

      if (hasSelectedHousehold) {
        return true;
      }

      return router.createUrlTree(['/seleccionar-hogar']);
    }),
  );
};
