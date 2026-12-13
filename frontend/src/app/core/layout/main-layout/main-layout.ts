import { Component, computed, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';

import { SidebarComponent } from '../sidebar/sidebar';
import { HouseholdService } from '../../../features/households/data-access/services/household.service';

@Component({
  selector: 'app-main-layout',
  standalone: true,
  imports: [RouterOutlet, SidebarComponent],
  templateUrl: './main-layout.html',
  styleUrl: './main-layout.scss',
})
export class MainLayoutComponent {
  private readonly householdService = inject(HouseholdService);

  readonly hasSelectedHousehold = computed(
    () => this.householdService.selectedHousehold() !== null,
  );
}
