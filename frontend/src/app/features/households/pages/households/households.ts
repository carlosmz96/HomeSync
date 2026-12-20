import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';

import { HouseholdService } from '../../data-access/services/household.service';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';

@Component({
  selector: 'app-households',
  standalone: true,
  imports: [ReactiveFormsModule, ButtonModule, InputTextModule],
  templateUrl: './households.html',
  styleUrl: './households.scss',
})
export class HouseholdsComponent {
  private readonly householdService = inject(HouseholdService);
  private readonly formBuilder = inject(FormBuilder);
  private readonly router = inject(Router);

  readonly households = this.householdService.households;
  readonly selectedHousehold = this.householdService.selectedHousehold;
  readonly loading = this.householdService.loading;
  readonly loadError = this.householdService.loadError;
  readonly createError = this.householdService.createError;

  readonly creating = signal(false);

  readonly householdForm = this.formBuilder.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(120), Validators.pattern(/\S/)]],
  });

  selectHousehold(householdId: string): void {
    this.householdService.selectHousehold(householdId);

    if (this.selectedHousehold()?.id === householdId) {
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
        next: () => this.router.navigateByUrl('/inicio'),
        error: () => {
          // El servicio ya publica el error en su Signal.
        },
      });
  }

  retryLoadHouseholds(): void {
    this.householdService.loadHouseholds().subscribe({
      error: () => {
        // El servicio ya actualiza loadError.
      },
    });
  }

  manageHousehold(householdId: string): void {
    this.router.navigate(['/hogares', householdId]);
  }
}
