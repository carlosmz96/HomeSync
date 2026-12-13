import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { signal } from '@angular/core';

import { HouseholdService } from './household.service';
import { Household } from '../models/household.model';
import { AuthStateService } from '../../../auth/data-access/services/auth-state.service';
import { API_CONFIG } from '../../../../core/config/api.config';

describe('HouseholdService', () => {
  let service: HouseholdService;
  let httpTestingController: HttpTestingController;

  const session = signal(null);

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

  beforeEach(() => {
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

    const request = httpTestingController.expectOne(`${API_CONFIG.baseUrl}/households`);

    expect(request.request.method).toBe('GET');

    request.flush(mockHouseholds);

    expect(service.households()).toEqual(mockHouseholds);
    expect(service.hasHouseholds()).toBe(true);
    expect(service.householdsLoaded()).toBe(true);
    expect(service.loading()).toBe(false);
  });

  it('should automatically select the only available household', () => {
    service.loadHouseholds().subscribe();

    const request = httpTestingController.expectOne(`${API_CONFIG.baseUrl}/households`);

    request.flush([mockHouseholds[0]]);

    expect(service.selectedHousehold()).toEqual(mockHouseholds[0]);
  });

  it('should not select a household when multiple households exist', () => {
    service.loadHouseholds().subscribe();

    const request = httpTestingController.expectOne(`${API_CONFIG.baseUrl}/households`);

    request.flush(mockHouseholds);

    expect(service.selectedHousehold()).toBeNull();
  });

  it('should select a household by its id', () => {
    service.loadHouseholds().subscribe();

    const request = httpTestingController.expectOne(`${API_CONFIG.baseUrl}/households`);

    request.flush(mockHouseholds);

    service.selectHousehold('household-2');

    expect(service.selectedHousehold()).toEqual(mockHouseholds[1]);
  });

  it('should not change the selection when the household does not exist', () => {
    service.loadHouseholds().subscribe();

    const request = httpTestingController.expectOne(`${API_CONFIG.baseUrl}/households`);

    request.flush(mockHouseholds);

    service.selectHousehold('invalid-id');

    expect(service.selectedHousehold()).toBeNull();
  });

  it('should expose an error when the request fails', () => {
    service.loadHouseholds().subscribe({
      error: () => {},
    });

    const request = httpTestingController.expectOne(`${API_CONFIG.baseUrl}/households`);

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

    const request = httpTestingController.expectOne(`${API_CONFIG.baseUrl}/households`);

    subscription.unsubscribe();

    expect(request.cancelled).toBe(true);
    expect(service.householdsLoaded()).toBe(false);
    expect(service.loading()).toBe(false);
  });
});
