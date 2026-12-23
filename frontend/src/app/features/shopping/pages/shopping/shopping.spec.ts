import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { of } from 'rxjs';
import { vi } from 'vitest';

import { HouseholdService } from '../../../households/data-access/services/household.service';
import { ShoppingList } from '../../data-access/models/shopping-list.model';
import { ShoppingService } from '../../data-access/services/shopping.service';
import { ShoppingComponent } from './shopping';

describe('ShoppingComponent', () => {
  let fixture: ComponentFixture<ShoppingComponent>;
  let component: ShoppingComponent;

  let household: ReturnType<typeof signal<{ id: string } | null>>;

  let shoppingService: {
    getActiveLists: ReturnType<typeof vi.fn>;
    getArchivedLists: ReturnType<typeof vi.fn>;
    createList: ReturnType<typeof vi.fn>;
    renameList: ReturnType<typeof vi.fn>;
    archiveList: ReturnType<typeof vi.fn>;
    restoreList: ReturnType<typeof vi.fn>;
    getItems: ReturnType<typeof vi.fn>;
  };

  const shoppingList: ShoppingList = {
    id: 'list-1',
    householdId: 'household-1',
    createdBy: 'user-1',
    name: 'Compra semanal',
    status: 'ACTIVE',
    createdAt: '2026-12-23T10:00:00',
    updatedAt: '2026-12-23T10:00:00',
    archivedAt: null,
  };

  async function stabilize(): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  beforeEach(async () => {
    household = signal({ id: 'household-1' });

    shoppingService = {
      getActiveLists: vi.fn().mockReturnValue(of([shoppingList])),
      getArchivedLists: vi.fn().mockReturnValue(of([])),
      createList: vi.fn().mockReturnValue(of(shoppingList)),
      renameList: vi.fn().mockReturnValue(of(shoppingList)),
      archiveList: vi.fn().mockReturnValue(of(undefined)),
      restoreList: vi.fn().mockReturnValue(of(shoppingList)),
      getItems: vi.fn().mockReturnValue(of([])),
    };

    await TestBed.configureTestingModule({
      imports: [ShoppingComponent],
      providers: [
        {
          provide: ShoppingService,
          useValue: shoppingService,
        },
        {
          provide: HouseholdService,
          useValue: {
            selectedHousehold: household,
          },
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ShoppingComponent);
    component = fixture.componentInstance;

    await stabilize();
  });

  // Inicialización

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  // Navegación

  it('should display the shopping lists when no list is selected', () => {
    expect(component.selectedList()).toBeNull();
    expect(fixture.debugElement.query(By.css('app-shopping-lists'))).toBeTruthy();
    expect(fixture.debugElement.query(By.css('app-shopping-items'))).toBeNull();
  });

  it('should select a list and display its items component', async () => {
    component.openList(shoppingList);

    await stabilize();

    expect(component.selectedList()).toEqual(shoppingList);
    expect(fixture.debugElement.query(By.css('app-shopping-items'))).toBeTruthy();
    expect(fixture.debugElement.query(By.css('app-shopping-lists'))).toBeNull();
    expect(shoppingService.getItems).toHaveBeenCalledWith('household-1', 'list-1', 'ALL');
  });

  it('should return to the lists view', async () => {
    component.openList(shoppingList);
    await stabilize();

    component.backToLists();
    await stabilize();

    expect(component.selectedList()).toBeNull();
    expect(fixture.debugElement.query(By.css('app-shopping-lists'))).toBeTruthy();
    expect(fixture.debugElement.query(By.css('app-shopping-items'))).toBeNull();
  });

  it('should clear the selected list when the household changes', async () => {
    component.openList(shoppingList);
    await stabilize();

    household.set({ id: 'household-2' });
    await stabilize();

    expect(component.selectedList()).toBeNull();
    expect(fixture.debugElement.query(By.css('app-shopping-lists'))).toBeTruthy();
  });
});
