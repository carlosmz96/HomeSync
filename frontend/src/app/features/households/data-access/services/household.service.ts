import { HttpClient } from '@angular/common/http';
import { computed, effect, inject, Injectable, signal } from '@angular/core';
import { catchError, finalize, Observable, tap, throwError } from 'rxjs';

import { API_CONFIG } from '../../../../core/config/api.config';
import { AuthStateService } from '../../../auth/data-access/services/auth-state.service';
import { AcceptInvitationRequest } from '../models/accept-invitation-request.model';
import { CreateInvitationResponse } from '../models/create-invitation-response.model';
import { HouseholdMember } from '../models/household-member.model';
import { Household } from '../models/household.model';
import { InvitationPreview } from '../models/invitation-preview.model';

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
    const userId = this.authState.session()?.id;

    if (household && userId) {
      this._selectedHousehold.set(household);

      localStorage.setItem(this.getSelectedHouseholdStorageKey(userId), household.id);
    }
  }

  createHousehold(name: string): Observable<Household> {
    this._loading.set(true);
    this._createError.set(null);

    return this.http.post<Household>(this.apiUrl, { name }).pipe(
      tap((household) => {
        this._households.update((households) => [...households, household]);
        this._selectedHousehold.set(household);

        const userId = this.authState.session()?.id;

        if (userId) {
          localStorage.setItem(this.getSelectedHouseholdStorageKey(userId), household.id);
        }
      }),
      catchError((error: unknown) => {
        this._createError.set('No se ha podido crear el hogar.');
        return throwError(() => error);
      }),
      finalize(() => this._loading.set(false)),
    );
  }

  createInvitation(householdId: string): Observable<CreateInvitationResponse> {
    return this.http.post<CreateInvitationResponse>(
      `${this.apiUrl}/${householdId}/invitations`,
      {},
    );
  }

  acceptInvitation(token: string): Observable<Household> {
    const request: AcceptInvitationRequest = { token };

    return this.http.post<Household>(`${this.apiUrl}/invitations/accept`, request).pipe(
      tap((household) => {
        this._households.update((households) => {
          const exists = households.some((item) => item.id === household.id);

          return exists ? households : [...households, household];
        });

        this.selectHousehold(household.id);
      }),
    );
  }

  previewInvitation(token: string): Observable<InvitationPreview> {
    return this.http.get<InvitationPreview>(`${this.apiUrl}/invitations/preview`, {
      params: { token },
    });
  }

  getHouseholdById(householdId: string): Observable<Household> {
    return this.http.get<Household>(`${this.apiUrl}/${householdId}`);
  }

  getHouseholdMembers(householdId: string): Observable<HouseholdMember[]> {
    return this.http.get<HouseholdMember[]>(`${this.apiUrl}/${householdId}/members`);
  }

  private updateSelection(households: Household[]): void {
    const userId = this.authState.session()?.id;

    if (!userId) {
      this._selectedHousehold.set(null);
      return;
    }

    const storageKey = this.getSelectedHouseholdStorageKey(userId);
    const savedHouseholdId = localStorage.getItem(storageKey);

    // Intentamos recuperar el último hogar seleccionado.
    const savedHousehold = households.find((household) => household.id === savedHouseholdId);

    if (savedHousehold) {
      this._selectedHousehold.set(savedHousehold);
      return;
    }

    // Si el hogar guardado ya no está disponible, limpiamos la preferencia.
    localStorage.removeItem(storageKey);

    // Si solo existe un hogar, lo seleccionamos automáticamente.
    const automaticSelection = households.length === 1 ? households[0] : null;

    this._selectedHousehold.set(automaticSelection);

    // Persistimos también la selección automática.
    if (automaticSelection) {
      localStorage.setItem(storageKey, automaticSelection.id);
    }
  }

  private getSelectedHouseholdStorageKey(userId: string): string {
    return `homesync.selectedHouseholdId.${userId}`;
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
