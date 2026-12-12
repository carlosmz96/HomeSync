import { Component, OnInit, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { timeout } from 'rxjs';

import { AuthService } from '../../data-access/services/auth.service';

type VerificationStatus = 'success' | 'error';

@Component({
  selector: 'app-verify-email',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './verify-email.html',
  styleUrl: './verify-email.scss',
})
export class VerifyEmailComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly authService = inject(AuthService);

  status: VerificationStatus = 'success';

  message = 'Tu cuenta se ha activado correctamente.';

  ngOnInit(): void {
    const token = this.route.snapshot.queryParamMap.get('token');

    if (!token) {
      this.showError('El enlace de verificación no contiene un token válido.');
      return;
    }

    this.authService
      .verifyEmail({ token })
      .pipe(timeout(10000))
      .subscribe({
        next: () => {
          this.status = 'success';
          this.message = 'Tu cuenta se ha activado correctamente.';
        },
        error: (error) => {
          this.showError(
            error.status === 400
              ? 'El enlace no es válido, ha caducado o ya se ha utilizado.'
              : 'No hemos podido confirmar la activación de tu cuenta. Inténtalo de nuevo más tarde.',
          );
        },
      });
  }

  private showError(message: string): void {
    this.status = 'error';
    this.message = message;
  }
}
