import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { API_CONFIG } from '../../../../core/config/api.config';
import { AuthStateService } from '../../../auth/data-access/services/auth-state.service';
import { HouseholdMember } from '../models/household-member.model';
import { Household } from '../models/household.model';
import { HouseholdService } from './household.service';

describe('HouseholdService', () => {
  let service: HouseholdService;
  let httpTestingController: HttpTestingController;

  const session = signal<{ id: string } | null>(null);

  const mockHouseholds: Household[] = [
    {
      id: 'household-1',
      name: 'Mi casa',
      timezone: 'Europe/Madrid',
      createdBy: 'user-1',
      createdAt: '2026-01-01T10:00:00Z',
    },
    {
      id: 'household-2',
      name: 'Casa de vacaciones',
      timezone: 'Europe/Madrid',
      createdBy: 'user-1',
      createdAt: '2026-01-02T10:00:00Z',
    },
  ];

  const apiUrl = `${API_CONFIG.baseUrl}/households`;

  function loadHouseholdsForUser(userId: string, households: Household[] = mockHouseholds): void {
    session.set({ id: userId });

    // Ejecutamos el effect que detecta el cambio de sesión.
    TestBed.tick();

    const request = httpTestingController.expectOne(apiUrl);

    expect(request.request.method).toBe('GET');

    request.flush(households);
  }

  beforeEach(() => {
    localStorage.clear();
    session.set(null);

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        HouseholdService,
        {
          provide: AuthStateService,
          useValue: {
            session: session.asReadonly(),
          },
        },
      ],
    });

    service = TestBed.inject(HouseholdService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('should load households from the backend', () => {
    service.loadHouseholds().subscribe();

    const request = httpTestingController.expectOne(apiUrl);

    expect(request.request.method).toBe('GET');

    request.flush(mockHouseholds);

    expect(service.households()).toEqual(mockHouseholds);
    expect(service.hasHouseholds()).toBe(true);
    expect(service.householdsLoaded()).toBe(true);
    expect(service.loading()).toBe(false);
  });

  it('should automatically select the only available household', () => {
    loadHouseholdsForUser('user-1', [mockHouseholds[0]]);

    expect(service.selectedHousehold()).toEqual(mockHouseholds[0]);
    expect(localStorage.getItem('homesync.selectedHouseholdId.user-1')).toBe('household-1');
  });

  it('should not select a household when multiple households exist and no preference is saved', () => {
    loadHouseholdsForUser('user-1');

    expect(service.selectedHousehold()).toBeNull();
  });

  it('should restore the previously selected household', () => {
    localStorage.setItem('homesync.selectedHouseholdId.user-1', 'household-2');

    loadHouseholdsForUser('user-1');

    expect(service.selectedHousehold()).toEqual(mockHouseholds[1]);
  });

  it('should remove the saved preference when the household is no longer available', () => {
    localStorage.setItem('homesync.selectedHouseholdId.user-1', 'household-2');

    loadHouseholdsForUser('user-1', [mockHouseholds[0]]);

    expect(service.selectedHousehold()).toEqual(mockHouseholds[0]);
    expect(localStorage.getItem('homesync.selectedHouseholdId.user-1')).toBe('household-1');
  });

  it('should select a household by its id and persist the selection', () => {
    loadHouseholdsForUser('user-1');

    service.selectHousehold('household-2');

    expect(service.selectedHousehold()).toEqual(mockHouseholds[1]);
    expect(localStorage.getItem('homesync.selectedHouseholdId.user-1')).toBe('household-2');
  });

  it('should not change the selection when the household does not exist', () => {
    loadHouseholdsForUser('user-1');

    service.selectHousehold('invalid-id');

    expect(service.selectedHousehold()).toBeNull();
  });

  it('should keep household preferences isolated between users', () => {
    localStorage.setItem('homesync.selectedHouseholdId.user-1', 'household-1');

    localStorage.setItem('homesync.selectedHouseholdId.user-2', 'household-2');

    loadHouseholdsForUser('user-2');

    expect(service.selectedHousehold()).toEqual(mockHouseholds[1]);
  });

  it('should persist the newly created household as selected', () => {
    loadHouseholdsForUser('user-1');

    const newHousehold: Household = {
      id: 'household-3',
      name: 'Nueva casa',
      timezone: 'Europe/Madrid',
      createdBy: 'user-1',
      createdAt: '2026-01-03T10:00:00Z',
    };

    service.createHousehold('Nueva casa').subscribe();

    const request = httpTestingController.expectOne(apiUrl);

    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ name: 'Nueva casa' });

    request.flush(newHousehold);

    expect(service.selectedHousehold()).toEqual(newHousehold);
    expect(service.households()).toContain(newHousehold);
    expect(localStorage.getItem('homesync.selectedHouseholdId.user-1')).toBe('household-3');
  });

  it('should expose an error when the request fails', () => {
    service.loadHouseholds().subscribe({
      error: () => {},
    });

    const request = httpTestingController.expectOne(apiUrl);

    request.flush('Server error', {
      status: 500,
      statusText: 'Internal Server Error',
    });

    expect(service.loadError()).toBe('No se han podido cargar los hogares.');
    expect(service.loading()).toBe(false);
    expect(service.householdsLoaded()).toBe(true);
  });

  it('should not mark households as loaded when the request is cancelled', () => {
    const subscription = service.loadHouseholds().subscribe();

    const request = httpTestingController.expectOne(apiUrl);

    subscription.unsubscribe();

    expect(request.cancelled).toBe(true);
    expect(service.householdsLoaded()).toBe(false);
    expect(service.loading()).toBe(false);
  });

  it('should reset the in-memory state when switching users without losing their preferences', () => {
    localStorage.setItem('homesync.selectedHouseholdId.user-1', 'household-1');

    localStorage.setItem('homesync.selectedHouseholdId.user-2', 'household-2');

    // Iniciamos sesión con el primer usuario.
    loadHouseholdsForUser('user-1');

    expect(service.selectedHousehold()).toEqual(mockHouseholds[0]);

    // Cerramos sesión.
    session.set(null);
    TestBed.tick();

    expect(service.selectedHousehold()).toBeNull();
    expect(service.households()).toEqual([]);
    expect(service.householdsLoaded()).toBe(false);

    // Iniciamos sesión con el segundo usuario.
    session.set({ id: 'user-2' });
    TestBed.tick();

    const request = httpTestingController.expectOne(apiUrl);
    request.flush(mockHouseholds);

    // Recuperamos la preferencia del segundo usuario.
    expect(service.selectedHousehold()).toEqual(mockHouseholds[1]);

    // La preferencia del primer usuario sigue intacta.
    expect(localStorage.getItem('homesync.selectedHouseholdId.user-1')).toBe('household-1');
  });

  it('should create a household invitation', () => {
    const response = {
      invitationId: 'invitation-1',
      householdId: 'household-1',
      token: 'invitation-token',
      expiresAt: '2026-01-08T10:00:00Z',
    };

    let result: typeof response | undefined;

    service.createInvitation('household-1').subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${apiUrl}/household-1/invitations`);

    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({});

    request.flush(response);

    expect(result).toEqual(response);
  });

  it('should accept a household invitation', () => {
    const household: Household = {
      id: 'household-3',
      name: 'Casa compartida',
      timezone: 'Europe/Madrid',
      createdBy: 'user-2',
      createdAt: '2026-01-03T10:00:00Z',
    };

    let result: Household | undefined;

    service.acceptInvitation('invitation-token').subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${apiUrl}/invitations/accept`);

    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ token: 'invitation-token' });

    request.flush(household);

    expect(result).toEqual(household);
  });

  it('should get a household by its id', () => {
    let result: Household | undefined;

    service.getHouseholdById('household-1').subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${apiUrl}/household-1`);

    expect(request.request.method).toBe('GET');

    request.flush(mockHouseholds[0]);

    expect(result).toEqual(mockHouseholds[0]);
  });

  it('should get household members', () => {
    const members: HouseholdMember[] = [
      {
        membershipId: 'membership-1',
        userId: 'user-1',
        displayName: 'Usuario Admin',
        email: 'admin@homesync.test',
        role: 'ADMIN',
      },
      {
        membershipId: 'membership-2',
        userId: 'user-2',
        displayName: 'Usuario Member',
        email: 'member@homesync.test',
        role: 'MEMBER',
      },
    ];

    let result: HouseholdMember[] | undefined;

    service.getHouseholdMembers('household-1').subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${apiUrl}/household-1/members`);

    expect(request.request.method).toBe('GET');

    request.flush(members);

    expect(result).toEqual(members);
  });
});
