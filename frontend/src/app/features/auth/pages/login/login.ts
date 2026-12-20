import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';

import { AuthService } from '../../data-access/services/auth.service';
import { AuthStateService } from '../../data-access/services/auth-state.service';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, ButtonModule, InputTextModule],
  templateUrl: './login.html',
  styleUrl: './login.scss',
})
export class LoginComponent {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly authState = inject(AuthStateService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  loading = false;
  errorMessage = '';

  readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
    password: ['', [Validators.required, Validators.maxLength(72)]],
  });

  onSubmit(): void {
    if (this.form.invalid || this.loading) {
      this.form.markAllAsTouched();
      return;
    }

    this.loading = true;
    this.errorMessage = '';

    this.authService.login(this.form.getRawValue()).subscribe({
      next: (response) => {
        this.authState.setSession(response);
        this.loading = false;

        const returnUrl = this.route.snapshot.queryParamMap.get('returnUrl');
        const destination = this.getSafeReturnUrl(returnUrl);

        this.router.navigateByUrl(destination);
      },
      error: (error: HttpErrorResponse) => {
        this.loading = false;

        switch (error.status) {
          case 401:
            this.errorMessage = 'El correo electrónico o la contraseña no son correctos.';
            break;

          case 403:
            this.errorMessage =
              'Tu cuenta todavía no está activa. Revisa tu correo electrónico y completa la verificación para poder iniciar sesión.';
            break;

          default:
            this.errorMessage = 'No se ha podido iniciar sesión. Inténtalo de nuevo más tarde.';
            break;
        }
      },
    });
  }

  private getSafeReturnUrl(returnUrl: string | null): string {
    if (
      !returnUrl ||
      !returnUrl.startsWith('/') ||
      returnUrl.startsWith('//') ||
      returnUrl.includes('\\')
    ) {
      return '/inicio';
    }

    return returnUrl;
  }
}
