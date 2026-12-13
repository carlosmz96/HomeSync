import { HttpClient } from '@angular/common/http';
import { computed, effect, inject, Injectable, signal } from '@angular/core';
import { catchError, finalize, Observable, tap, throwError } from 'rxjs';

import { API_CONFIG } from '../../../../core/config/api.config';
import { AuthStateService } from '../../../auth/data-access/services/auth-state.service';
import { Household } from '../models/household.model';

@Injectable({
  providedIn: 'root',
})
export class HouseholdService {
  private readonly http = inject(HttpClient);
  private readonly authState = inject(AuthStateService);

  private readonly apiUrl = `${API_CONFIG.baseUrl}/households`;

  private readonly _households = signal<Household[]>([]);
  private readonly _selectedHousehold = signal<Household | null>(null);
  private readonly _householdsLoaded = signal(false);
  private readonly _loading = signal(false);
  private readonly _loadError = signal<string | null>(null);
  private readonly _createError = signal<string | null>(null);

  private currentUserId: string | null = null;

  readonly households = this._households.asReadonly();
  readonly selectedHousehold = this._selectedHousehold.asReadonly();
  readonly householdsLoaded = this._householdsLoaded.asReadonly();
  readonly loading = this._loading.asReadonly();
  readonly loadError = this._loadError.asReadonly();
  readonly createError = this._createError.asReadonly();

  readonly hasHouseholds = computed(() => this._households().length > 0);

  constructor() {
    effect((onCleanup) => {
      const userId = this.authState.session()?.id ?? null;

      // No hacemos nada si el usuario sigue siendo el mismo.
      if (userId === this.currentUserId) {
        return;
      }

      this.currentUserId = userId;
      this.reset();

      // Si no hay sesión, no cargamos hogares.
      if (!userId) {
        return;
      }

      // Cargamos los hogares al detectar una nueva sesión.
      const subscription = this.loadHouseholds().subscribe({
        error: () => {
          // El error ya queda reflejado en el Signal correspondiente.
        },
      });

      // Cancelamos la petición si cambia la sesión.
      onCleanup(() => subscription.unsubscribe());
    });
  }

  loadHouseholds(): Observable<Household[]> {
    this._loading.set(true);
    this._loadError.set(null);

    return this.http.get<Household[]>(this.apiUrl).pipe(
      tap((households) => {
        this._households.set(households);
        this.updateSelection(households);
        this._householdsLoaded.set(true);
      }),
      catchError((error: unknown) => {
        this._loadError.set('No se han podido cargar los hogares.');
        this._householdsLoaded.set(true);
        return throwError(() => error);
      }),
      finalize(() => this._loading.set(false)),
    );
  }

  selectHousehold(householdId: string): void {
    const household = this._households().find((item) => item.id === householdId);

    if (household) {
      this._selectedHousehold.set(household);
    }
  }

  createHousehold(name: string): Observable<Household> {
    this._loading.set(true);
    this._createError.set(null);

    return this.http.post<Household>(this.apiUrl, { name }).pipe(
      tap((household) => {
        this._households.update((households) => [...households, household]);

        // El hogar recién creado pasa a ser el activo.
        this._selectedHousehold.set(household);
      }),
      catchError((error: unknown) => {
        this._createError.set('No se ha podido crear el hogar.');
        return throwError(() => error);
      }),
      finalize(() => this._loading.set(false)),
    );
  }

  private updateSelection(households: Household[]): void {
    const currentSelection = this._selectedHousehold();

    // Conservamos la selección si sigue existiendo.
    if (currentSelection) {
      const updatedSelection = households.find((item) => item.id === currentSelection.id);

      if (updatedSelection) {
        this._selectedHousehold.set(updatedSelection);
        return;
      }
    }

    // Si solo existe un hogar, lo seleccionamos automáticamente.
    // Si hay varios, el usuario debe elegir.
    this._selectedHousehold.set(households.length === 1 ? households[0] : null);
  }

  private reset(): void {
    this._households.set([]);
    this._selectedHousehold.set(null);
    this._householdsLoaded.set(false);
    this._loading.set(false);
    this._loadError.set(null);
    this._createError.set(null);
  }
}
