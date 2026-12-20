import { Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { finalize } from 'rxjs';

import { HouseholdService } from '../../data-access/services/household.service';
import { InvitationPreview } from '../../data-access/models/invitation-preview.model';
import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ButtonModule } from 'primeng/button';

@Component({
  selector: 'app-accept-invitation',
  standalone: true,
  imports: [DatePipe, ButtonModule],
  templateUrl: './accept-invitation.html',
  styleUrl: './accept-invitation.scss',
})
export class AcceptInvitationComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly householdService = inject(HouseholdService);

  readonly token = this.route.snapshot.queryParamMap.get('token');

  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly preview = signal<InvitationPreview | null>(null);
  readonly previewLoading = signal(false);
  readonly previewError = signal<string | null>(null);

  readonly invalidToken = computed(() => !this.token);

  constructor() {
    this.loadInvitationPreview();
  }

  acceptInvitation(): void {
    if (!this.token || this.loading()) {
      return;
    }

    this.loading.set(true);
    this.error.set(null);

    this.householdService
      .acceptInvitation(this.token)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: () => {
          this.router.navigate(['/inicio']);
        },
        error: (error: HttpErrorResponse) => {
          switch (error.status) {
            case 400:
              this.error.set(
                'Esta invitación ya no está disponible. Puede haber caducado, haber sido revocada o ya se ha utilizado.',
              );
              break;

            case 409:
              this.error.set('Ya perteneces a este hogar.');
              break;

            default:
              this.error.set(
                'No se ha podido aceptar la invitación. Inténtalo de nuevo más tarde.',
              );
              break;
          }
        },
      });
  }

  loadInvitationPreview(): void {
    if (!this.token) {
      return;
    }

    this.previewLoading.set(true);
    this.previewError.set(null);

    this.householdService
      .previewInvitation(this.token)
      .pipe(finalize(() => this.previewLoading.set(false)))
      .subscribe({
        next: (preview) => {
          this.preview.set(preview);
        },
        error: () => {
          this.previewError.set('Esta invitación no es válida, ha caducado o ya se ha utilizado.');
        },
      });
  }
}
