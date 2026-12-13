import { Component, computed, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { finalize } from 'rxjs';

import { AuthService } from '../../../features/auth/data-access/services/auth.service';
import { AuthStateService } from '../../../features/auth/data-access/services/auth-state.service';
import { HouseholdService } from '../../../features/households/data-access/services/household.service';

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './sidebar.html',
  styleUrl: './sidebar.scss',
})
export class SidebarComponent {
  private readonly authService = inject(AuthService);
  private readonly authState = inject(AuthStateService);
  private readonly householdService = inject(HouseholdService);
  private readonly router = inject(Router);

  readonly session = this.authState.session;
  readonly hasSelectedHousehold = computed(
    () => this.householdService.selectedHousehold() !== null,
  );

  loggingOut = false;
  logoutError = '';

  accountMenuOpen = false;

  logout(): void {
    if (this.loggingOut) {
      return;
    }

    this.accountMenuOpen = false;
    this.loggingOut = true;
    this.logoutError = '';

    this.authService
      .logout()
      .pipe(
        finalize(() => {
          this.authState.clearSession();
          this.loggingOut = false;
          this.router.navigate(['/login']);
        }),
      )
      .subscribe({
        error: () => {
          this.logoutError = 'No se ha podido contactar con el servidor para revocar la sesión.';
        },
      });
  }

  toggleAccountMenu(): void {
    this.accountMenuOpen = !this.accountMenuOpen;
  }
}
