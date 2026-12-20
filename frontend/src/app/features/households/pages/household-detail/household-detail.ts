import { Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin, finalize } from 'rxjs';

import { DatePipe } from '@angular/common';

import { HouseholdService } from '../../data-access/services/household.service';
import { AuthStateService } from '../../../auth/data-access/services/auth-state.service';
import { Household } from '../../data-access/models/household.model';
import { HouseholdMember } from '../../data-access/models/household-member.model';
import { CreateInvitationResponse } from '../../data-access/models/create-invitation-response.model';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';

@Component({
  selector: 'app-household-detail',
  standalone: true,
  imports: [DatePipe, RouterLink, ButtonModule, InputTextModule],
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

  readonly creatingInvitation = signal(false);
  readonly invitation = signal<CreateInvitationResponse | null>(null);
  readonly invitationError = signal<string | null>(null);
  readonly invitationUrl = computed(() => {
    const token = this.invitation()?.token;

    if (!token) {
      return null;
    }

    return `${window.location.origin}/aceptar-invitacion?token=${encodeURIComponent(token)}`;
  });

  readonly copied = signal(false);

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

  createInvitation(): void {
    this.copied.set(false);

    if (!this.householdId || this.creatingInvitation()) {
      return;
    }

    this.creatingInvitation.set(true);
    this.invitationError.set(null);
    this.invitation.set(null);

    this.householdService
      .createInvitation(this.householdId)
      .pipe(finalize(() => this.creatingInvitation.set(false)))
      .subscribe({
        next: (invitation) => {
          this.invitation.set(invitation);
        },
        error: () => {
          this.invitationError.set('No se ha podido generar la invitación.');
        },
      });
  }

  async copyInvitationUrl(): Promise<void> {
    const url = this.invitationUrl();

    if (!url) {
      return;
    }

    try {
      await navigator.clipboard.writeText(url);
      this.copied.set(true);
      this.invitationError.set(null);
    } catch {
      this.copied.set(false);
      this.invitationError.set('No se ha podido copiar el enlace.');
    }
  }
}
