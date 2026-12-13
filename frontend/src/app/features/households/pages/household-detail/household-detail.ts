import { Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { forkJoin, finalize } from 'rxjs';

import { HouseholdService } from '../../data-access/services/household.service';
import { AuthStateService } from '../../../auth/data-access/services/auth-state.service';
import { Household } from '../../data-access/models/household.model';
import { HouseholdMember } from '../../data-access/models/household-member.model';

@Component({
  selector: 'app-household-detail',
  standalone: true,
  templateUrl: './household-detail.html',
  styleUrl: './household-detail.scss',
})
export class HouseholdDetailComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly householdService = inject(HouseholdService);
  private readonly authState = inject(AuthStateService);

  readonly household = signal<Household | null>(null);
  readonly members = signal<HouseholdMember[]>([]);
  readonly loading = signal(false);
  readonly loadError = signal<string | null>(null);

  readonly isAdmin = computed(() => {
    const currentUserId = this.authState.session()?.id;

    return this.members().some(
      (member) => member.userId === currentUserId && member.role === 'ADMIN',
    );
  });

  private readonly householdId = this.route.snapshot.paramMap.get('id');

  constructor() {
    this.loadHousehold();
  }

  loadHousehold(): void {
    if (!this.householdId) {
      this.loadError.set('No se ha especificado un hogar válido.');
      return;
    }

    this.loading.set(true);
    this.loadError.set(null);

    forkJoin({
      household: this.householdService.getHouseholdById(this.householdId),
      members: this.householdService.getHouseholdMembers(this.householdId),
    })
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: ({ household, members }) => {
          this.household.set(household);
          this.members.set(members);
        },
        error: () => {
          this.loadError.set('No se ha podido cargar la información del hogar.');
        },
      });
  }
}
