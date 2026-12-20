import { Component, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { finalize } from 'rxjs';

import { HouseholdService } from '../../data-access/services/household.service';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';

@Component({
  selector: 'app-household-selector',
  standalone: true,
  imports: [ReactiveFormsModule, ButtonModule, InputTextModule],
  templateUrl: './household-selector.html',
  styleUrl: './household-selector.scss',
})
export class HouseholdSelector {
  private readonly householdService = inject(HouseholdService);
  private readonly formBuilder = inject(FormBuilder);
  private readonly router = inject(Router);

  readonly households = this.householdService.households;
  readonly selectedHousehold = this.householdService.selectedHousehold;
  readonly loading = this.householdService.loading;
  readonly loadError = this.householdService.loadError;
  readonly createError = this.householdService.createError;

  readonly creating = signal(false);

  readonly hasMultipleHouseholds = computed(() => this.households().length > 1);

  readonly householdForm = this.formBuilder.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(120), Validators.pattern(/\S/)]],
  });

  selectHousehold(householdId: string): void {
    this.householdService.selectHousehold(householdId);

    if (this.householdService.selectedHousehold()?.id === householdId) {
      this.router.navigateByUrl('/inicio');
    }
  }

  createHousehold(): void {
    if (this.householdForm.invalid || this.creating() || this.loading()) {
      this.householdForm.markAllAsTouched();
      return;
    }

    const name = this.householdForm.controls.name.value.trim();

    this.creating.set(true);

    this.householdService
      .createHousehold(name)
      .pipe(finalize(() => this.creating.set(false)))
      .subscribe({
        next: () => {
          this.router.navigateByUrl('/inicio');
        },
        // HouseholdService ya publica el error en su Signal.
        error: () => {},
      });
  }

  retryLoadHouseholds(): void {
    this.householdService.loadHouseholds().subscribe({
      error: () => {
        // El servicio ya actualiza loadError.
      },
    });
  }
}
