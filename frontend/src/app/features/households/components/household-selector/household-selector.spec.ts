import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { signal } from '@angular/core';
import { of, Observable } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { HouseholdSelector } from './household-selector';
import { HouseholdService } from '../../data-access/services/household.service';
import { Household } from '../../data-access/models/household.model';

function createHousehold(name: string): Household {
  return {
    id: 'household-1',
    name,
    timezone: 'Europe/Madrid',
    createdBy: 'user-1',
    createdAt: '2026-12-13T10:00:00Z',
  };
}

class HouseholdServiceMock {
  readonly households = signal<Household[]>([]);
  readonly selectedHousehold = signal<Household | null>(null);
  readonly loading = signal(false);
  readonly loadError = signal<string | null>(null);
  readonly createError = signal<string | null>(null);

  readonly loadHouseholds = vi.fn((): Observable<Household[]> => of([]));

  readonly createHousehold = vi.fn((name: string): Observable<Household> =>
    of(createHousehold(name)),
  );

  readonly selectHousehold = vi.fn();
}

describe('HouseholdSelector', () => {
  let fixture: ComponentFixture<HouseholdSelector>;
  let component: HouseholdSelector;
  let householdService: HouseholdServiceMock;
  let router: Router;

  beforeEach(async () => {
    householdService = new HouseholdServiceMock();

    await TestBed.configureTestingModule({
      imports: [HouseholdSelector],
      providers: [
        provideRouter([]),
        {
          provide: HouseholdService,
          useValue: householdService,
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(HouseholdSelector);
    component = fixture.componentInstance;
    router = TestBed.inject(Router);

    fixture.detectChanges();
  });

  it('should create the component', () => {
    expect(component).toBeTruthy();
  });

  it('should display the welcome form when there are no households', () => {
    const compiled = fixture.nativeElement as HTMLElement;

    expect(compiled.querySelector('.household-empty')).not.toBeNull();
    expect(compiled.querySelector('#household-name')).not.toBeNull();
  });

  it('should display a load error and allow retrying', () => {
    householdService.loadError.set('No se han podido cargar los hogares.');
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;

    expect(compiled.textContent).toContain('No se han podido cargar los hogares.');
    expect(compiled.textContent).toContain('Reintentar');

    compiled.querySelector('button')?.click();

    expect(householdService.loadHouseholds).toHaveBeenCalled();
  });

  it('should keep the form visible when household creation fails', () => {
    householdService.createError.set('No se ha podido crear el hogar.');
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;

    expect(compiled.querySelector('.household-empty')).not.toBeNull();
    expect(compiled.querySelector('#household-name')).not.toBeNull();
    expect(compiled.textContent).toContain('No se ha podido crear el hogar.');
  });

  it('should create a household and navigate to inicio', () => {
    const navigateSpy = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);

    component.householdForm.controls.name.setValue('Nuestra casa');
    component.createHousehold();

    expect(householdService.createHousehold).toHaveBeenCalledWith('Nuestra casa');
    expect(navigateSpy).toHaveBeenCalledWith('/inicio');
  });

  it('should display the selection when multiple households exist', () => {
    householdService.households.set([
      createHousehold('Casa principal'),
      {
        ...createHousehold('Casa secundaria'),
        id: 'household-2',
      },
    ]);

    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;

    expect(compiled.querySelector('.household-selection')).not.toBeNull();
    expect(compiled.textContent).toContain('Casa principal');
    expect(compiled.textContent).toContain('Casa secundaria');
  });
});
