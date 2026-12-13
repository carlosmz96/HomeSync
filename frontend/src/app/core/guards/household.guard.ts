import { inject } from '@angular/core';
import { CanActivateChildFn, Router } from '@angular/router';

import { HouseholdService } from '../../features/households/data-access/services/household.service';

export const householdGuard: CanActivateChildFn = (childRoute) => {
  const householdService = inject(HouseholdService);
  const router = inject(Router);

  const hasSelectedHousehold = householdService.selectedHousehold() !== null;

  // La pantalla de selección debe ser accesible sin hogar activo.
  if (childRoute.routeConfig?.path === 'seleccionar-hogar') {
    return hasSelectedHousehold ? router.createUrlTree(['/inicio']) : true;
  }

  if (hasSelectedHousehold) {
    return true;
  }

  return router.createUrlTree(['/seleccionar-hogar']);
};
