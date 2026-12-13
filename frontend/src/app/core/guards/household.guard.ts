import { inject } from '@angular/core';
import { toObservable } from '@angular/core/rxjs-interop';
import { CanActivateChildFn, Router } from '@angular/router';
import { filter, map, take } from 'rxjs';

import { HouseholdService } from '../../features/households/data-access/services/household.service';

export const householdGuard: CanActivateChildFn = () => {
  const householdService = inject(HouseholdService);
  const router = inject(Router);

  return toObservable(householdService.householdsLoaded).pipe(
    filter((loaded) => loaded),
    take(1),
    map(() => {
      if (householdService.selectedHousehold()) {
        return true;
      }

      return router.createUrlTree(['/hogares']);
    }),
  );
};
