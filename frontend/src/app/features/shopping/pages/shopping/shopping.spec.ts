import { signal } from '@angular/core';
import { TestBed, ComponentFixture } from '@angular/core/testing';
import { Observable, of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { ShoppingComponent } from './shopping';
import { ShoppingService } from '../../data-access/services/shopping.service';
import { HouseholdService } from '../../../households/data-access/services/household.service';
import { ShoppingList } from '../../data-access/models/shopping-list.model';
import { ShoppingItem } from '../../data-access/models/shopping-item.model';

describe('ShoppingComponent', () => {
  let fixture: ComponentFixture<ShoppingComponent>;
  let component: ShoppingComponent;

  let household: ReturnType<typeof signal<{ id: string } | null>>;

  let shoppingService: {
    getActiveLists: ReturnType<typeof vi.fn>;
    getItems: ReturnType<typeof vi.fn>;
    createList: ReturnType<typeof vi.fn>;
    createItem: ReturnType<typeof vi.fn>;
    updateItem: ReturnType<typeof vi.fn>;
    deleteItem: ReturnType<typeof vi.fn>;
    markPurchased: ReturnType<typeof vi.fn>;
    markPending: ReturnType<typeof vi.fn>;
    getArchivedLists: ReturnType<typeof vi.fn>;
    restoreList: ReturnType<typeof vi.fn>;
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

  const anotherList: ShoppingList = {
    ...shoppingList,
    id: 'list-2',
    name: 'Compra mensual',
  };

  const archivedList: ShoppingList = {
    ...shoppingList,
    status: 'ARCHIVED',
    archivedAt: '2026-12-22T10:00:00',
  };

  const shoppingItem: ShoppingItem = {
    id: 'item-1',
    householdId: 'household-1',
    shoppingListId: 'list-1',
    name: 'Leche',
    quantity: 2,
    unit: 'litros',
    category: 'Lácteos',
    note: 'Sin lactosa',
    purchased: false,
    createdBy: 'user-1',
    purchasedBy: null,
    createdAt: '2026-12-23T10:00:00',
    updatedAt: '2026-12-23T10:00:00',
    purchasedAt: null,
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
      getItems: vi.fn().mockReturnValue(of([])),
      createList: vi.fn().mockReturnValue(of(shoppingList)),
      createItem: vi.fn().mockReturnValue(of(shoppingItem)),
      updateItem: vi.fn().mockReturnValue(of(shoppingItem)),
      deleteItem: vi.fn().mockReturnValue(of(undefined)),
      markPurchased: vi.fn().mockReturnValue(of(shoppingItem)),
      markPending: vi.fn().mockReturnValue(of(shoppingItem)),
      getArchivedLists: vi.fn().mockReturnValue(of([])),
      restoreList: vi.fn().mockReturnValue(of(shoppingList)),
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

  // Carga de listas

  it('should load active lists when a household is selected', () => {
    expect(shoppingService.getActiveLists).toHaveBeenCalledWith('household-1');
    expect(component.lists()).toEqual([shoppingList]);
    expect(component.loading()).toBe(false);
  });

  it('should clear lists when there is no selected household', async () => {
    household.set(null);

    await stabilize();

    expect(component.lists()).toEqual([]);
    expect(component.error()).toBeNull();
    expect(component.loading()).toBe(false);
  });

  it('should expose an error when loading lists fails', async () => {
    shoppingService.getActiveLists.mockReturnValueOnce(
      new Observable((subscriber) => {
        subscriber.error(new Error('Network error'));
      }),
    );

    component.retryLoadLists();

    await stabilize();

    expect(component.error()).toBe('No se han podido cargar las listas de compra.');
    expect(component.loading()).toBe(false);
  });

  // Restauración de listas
  describe('restoreList', () => {
    beforeEach(() => {
      component.archivedLists.set([archivedList]);
      component.lists.set([]);
      component.showArchivedLists.set(true);
    });

    it('should restore an archived list and update local state', async () => {
      const restoredList: ShoppingList = {
        ...archivedList,
        status: 'ACTIVE',
        archivedAt: null,
      };

      shoppingService.restoreList.mockReturnValueOnce(of(restoredList));

      component.restoreList(archivedList);
      await stabilize();

      expect(shoppingService.restoreList).toHaveBeenCalledWith('household-1', 'list-1');
      expect(component.archivedLists()).toEqual([]);
      expect(component.lists()).toEqual([restoredList]);
      expect(component.restoringList()).toBe(false);
      expect(component.restoringListId()).toBeNull();
      expect(component.restoreListError()).toBeNull();
    });

    it('should expose an error when restoring a list fails', async () => {
      shoppingService.restoreList.mockReturnValueOnce(throwError(() => new Error('Network error')));

      component.restoreList(archivedList);
      await stabilize();

      expect(component.archivedLists()).toEqual([archivedList]);
      expect(component.lists()).toEqual([]);
      expect(component.restoreListError()).toBe(
        'No se ha podido restaurar la lista. Inténtalo de nuevo.',
      );
      expect(component.restoreListErrorId()).toBe('list-1');
      expect(component.restoringList()).toBe(false);
      expect(component.restoringListId()).toBeNull();
    });

    it('should not restore another list while a restoration is in progress', () => {
      component.restoringList.set(true);

      component.restoreList(archivedList);

      expect(shoppingService.restoreList).not.toHaveBeenCalled();
    });

    it('should expose an error when there is no selected household', () => {
      household.set(null);

      component.restoreList(archivedList);

      expect(shoppingService.restoreList).not.toHaveBeenCalled();
      expect(component.restoreListError()).toBe('No se ha podido identificar el hogar.');
    });
  });

  // Selección de listas

  it('should select a list and load its items', async () => {
    shoppingService.getItems.mockReturnValueOnce(of([shoppingItem]));

    component.openList(shoppingList);

    await stabilize();

    expect(component.selectedList()).toEqual(shoppingList);
    expect(shoppingService.getItems).toHaveBeenCalledWith('household-1', 'list-1', 'ALL');
    expect(component.items()).toEqual([shoppingItem]);
  });

  it('should reset the filter when opening another list', async () => {
    component.itemFilter.set('PURCHASED');

    component.openList(anotherList);

    await stabilize();

    expect(component.selectedList()).toEqual(anotherList);
    expect(component.itemFilter()).toBe('ALL');
  });

  it('should clear the selected list when returning to the lists view', async () => {
    component.openList(shoppingList);

    await stabilize();

    component.backToLists();

    await stabilize();

    expect(component.selectedList()).toBeNull();
    expect(component.items()).toEqual([]);
    expect(component.itemsError()).toBeNull();
  });

  // Filtros

  it('should load pending items when selecting the pending filter', async () => {
    component.openList(shoppingList);

    await stabilize();

    component.setItemFilter('PENDING');

    await stabilize();

    expect(shoppingService.getItems).toHaveBeenLastCalledWith('household-1', 'list-1', 'PENDING');
  });

  it('should load purchased items when selecting the purchased filter', async () => {
    component.openList(shoppingList);

    await stabilize();

    component.setItemFilter('PURCHASED');

    await stabilize();

    expect(shoppingService.getItems).toHaveBeenLastCalledWith('household-1', 'list-1', 'PURCHASED');
  });

  it('should not reload items when selecting the current filter', async () => {
    component.openList(shoppingList);

    await stabilize();

    const callsBefore = shoppingService.getItems.mock.calls.length;

    component.setItemFilter('ALL');

    await stabilize();

    expect(shoppingService.getItems).toHaveBeenCalledTimes(callsBefore);
  });

  it('should cancel the previous request when changing lists', async () => {
    let cancelled = false;

    const firstRequest = new Observable<ShoppingItem[]>(() => {
      return () => {
        cancelled = true;
      };
    });

    shoppingService.getItems
      .mockReturnValueOnce(firstRequest)
      .mockReturnValueOnce(of([shoppingItem]));

    component.openList(shoppingList);

    await stabilize();

    component.openList(anotherList);

    await stabilize();

    expect(cancelled).toBe(true);
    expect(component.items()).toEqual([shoppingItem]);
  });

  it('should expose an error when loading items fails', async () => {
    shoppingService.getItems.mockReturnValueOnce(
      new Observable((subscriber) => {
        subscriber.error(new Error('Network error'));
      }),
    );

    component.openList(shoppingList);

    await stabilize();

    expect(component.itemsError()).toBe('No se han podido cargar los productos.');
    expect(component.loadingItems()).toBe(false);
  });

  // Creación de listas
  describe('createList', () => {
    beforeEach(() => {
      component.openCreateForm();
    });

    it('should create a list and update the local state', async () => {
      const newList: ShoppingList = {
        ...shoppingList,
        id: 'list-2',
        name: 'Compra mensual',
      };

      shoppingService.createList.mockReturnValueOnce(of(newList));

      component.listForm.controls.name.setValue('Compra mensual');
      component.createList();

      await stabilize();

      expect(shoppingService.createList).toHaveBeenCalledWith('household-1', {
        name: 'Compra mensual',
      });
      expect(component.lists()).toContain(newList);
      expect(component.showCreateForm()).toBe(false);
      expect(component.saving()).toBe(false);
    });

    it('should trim the list name before creating it', async () => {
      component.listForm.controls.name.setValue('  Compra mensual  ');

      component.createList();
      await stabilize();

      expect(shoppingService.createList).toHaveBeenCalledWith('household-1', {
        name: 'Compra mensual',
      });
    });

    it('should not create a list when the form is invalid', () => {
      component.listForm.controls.name.setValue('   ');

      component.createList();

      expect(shoppingService.createList).not.toHaveBeenCalled();
      expect(component.listForm.controls.name.touched).toBe(true);
    });

    it('should expose an error when there is no selected household', () => {
      household.set(null);
      component.listForm.controls.name.setValue('Compra mensual');

      component.createList();

      expect(shoppingService.createList).not.toHaveBeenCalled();
      expect(component.createError()).toBe('No hay ningún hogar seleccionado.');
    });

    it('should expose an error when list creation fails', async () => {
      shoppingService.createList.mockReturnValueOnce(throwError(() => new Error('Network error')));

      component.listForm.controls.name.setValue('Compra mensual');
      component.createList();

      await stabilize();

      expect(component.createError()).toBe('No se ha podido crear la lista. Inténtalo de nuevo.');
      expect(component.saving()).toBe(false);
    });

    it('should not create a list when the form is already saving', () => {
      component.saving.set(true);
      component.listForm.controls.name.setValue('Compra mensual');

      component.createList();

      expect(shoppingService.createList).not.toHaveBeenCalled();
    });
  });

  // Creación de productos
  describe('createItem', () => {
    beforeEach(async () => {
      component.openList(shoppingList);
      await stabilize();
      component.openCreateItemForm();
    });

    it('should create an item and update the local state', async () => {
      shoppingService.createItem.mockReturnValueOnce(of(shoppingItem));

      component.itemForm.controls.name.setValue('Leche');
      component.itemForm.controls.quantity.setValue('2');
      component.itemForm.controls.unit.setValue('litros');
      component.itemForm.controls.category.setValue('Lácteos');
      component.itemForm.controls.note.setValue('Sin lactosa');

      component.createItem();
      await stabilize();

      expect(shoppingService.createItem).toHaveBeenCalledWith('household-1', 'list-1', {
        name: 'Leche',
        quantity: 2,
        unit: 'litros',
        category: 'Lácteos',
        note: 'Sin lactosa',
      });
      expect(component.items()).toContain(shoppingItem);
      expect(component.showCreateItemForm()).toBe(false);
      expect(component.savingItem()).toBe(false);
    });

    it('should normalize optional fields when creating an item', async () => {
      component.itemForm.controls.name.setValue('Leche');

      component.createItem();
      await stabilize();

      expect(shoppingService.createItem).toHaveBeenCalledWith('household-1', 'list-1', {
        name: 'Leche',
        quantity: null,
        unit: null,
        category: null,
        note: null,
      });
    });

    it('should not create an item when the form is invalid', () => {
      component.itemForm.controls.name.setValue('   ');

      component.createItem();

      expect(shoppingService.createItem).not.toHaveBeenCalled();
    });

    it('should expose an error when item creation fails', async () => {
      shoppingService.createItem.mockReturnValueOnce(throwError(() => new Error('Network error')));

      component.itemForm.controls.name.setValue('Leche');
      component.createItem();
      await stabilize();

      expect(component.createItemError()).toBe(
        'No se ha podido añadir el producto. Inténtalo de nuevo.',
      );
      expect(component.savingItem()).toBe(false);
    });
  });

  // Edición de productos
  describe('updateItem', () => {
    beforeEach(async () => {
      component.openList(shoppingList);
      await stabilize();
      component.items.set([shoppingItem]);
      component.openEditItemForm(shoppingItem);
    });

    it('should load item data into the edit form', () => {
      expect(component.editingItemId()).toBe('item-1');
      expect(component.itemForm.getRawValue()).toEqual({
        name: 'Leche',
        quantity: '2',
        unit: 'litros',
        category: 'Lácteos',
        note: 'Sin lactosa',
      });
    });

    it('should update an item and synchronize local state', async () => {
      const updatedItem: ShoppingItem = {
        ...shoppingItem,
        name: 'Leche entera',
      };

      shoppingService.updateItem.mockReturnValueOnce(of(updatedItem));
      component.itemForm.controls.name.setValue('Leche entera');

      component.updateItem();
      await stabilize();

      expect(shoppingService.updateItem).toHaveBeenCalledWith('household-1', 'list-1', 'item-1', {
        name: 'Leche entera',
        quantity: 2,
        unit: 'litros',
        category: 'Lácteos',
        note: 'Sin lactosa',
      });

      expect(component.items()).toEqual([updatedItem]);
      expect(component.editingItemId()).toBeNull();
      expect(component.showCreateItemForm()).toBe(false);
      expect(component.updatingItem()).toBe(false);
    });

    it('should expose an error when item update fails', async () => {
      shoppingService.updateItem.mockReturnValueOnce(throwError(() => new Error('Network error')));

      component.itemForm.controls.name.setValue('Leche entera');
      component.updateItem();
      await stabilize();

      expect(component.updateItemError()).toBe(
        'No se ha podido actualizar el producto. Inténtalo de nuevo.',
      );
      expect(component.updatingItem()).toBe(false);
    });
  });

  // Eliminación de productos
  describe('deleteItem', () => {
    beforeEach(async () => {
      component.openList(shoppingList);
      await stabilize();
      component.items.set([shoppingItem]);
    });

    it('should request item deletion', () => {
      component.requestDeleteItem('item-1');

      expect(component.deletingItemId()).toBe('item-1');
      expect(component.deleteItemError()).toBeNull();
    });

    it('should cancel item deletion', () => {
      component.requestDeleteItem('item-1');
      component.cancelDeleteItem();

      expect(component.deletingItemId()).toBeNull();
    });

    it('should delete an item and update local state', async () => {
      shoppingService.deleteItem.mockReturnValueOnce(of(undefined));

      component.requestDeleteItem('item-1');
      component.confirmDeleteItem(shoppingItem);
      await stabilize();

      expect(shoppingService.deleteItem).toHaveBeenCalledWith('household-1', 'list-1', 'item-1');
      expect(component.items()).toEqual([]);
      expect(component.deletingItemId()).toBeNull();
      expect(component.deletingItem()).toBe(false);
    });

    it('should expose an error when item deletion fails', async () => {
      shoppingService.deleteItem.mockReturnValueOnce(throwError(() => new Error('Network error')));

      component.requestDeleteItem('item-1');
      component.confirmDeleteItem(shoppingItem);
      await stabilize();

      expect(component.deleteItemError()).toBe(
        'No se ha podido eliminar el producto. Inténtalo de nuevo.',
      );
      expect(component.deletingItem()).toBe(false);
    });
  });

  // Cambio de estado de compra
  describe('togglePurchased', () => {
    beforeEach(async () => {
      component.openList(shoppingList);
      await stabilize();
      component.items.set([shoppingItem]);
    });

    it('should mark a pending item as purchased', async () => {
      const purchasedItem: ShoppingItem = {
        ...shoppingItem,
        purchased: true,
        purchasedBy: 'user-1',
        purchasedAt: '2026-12-23T12:00:00',
      };

      shoppingService.markPurchased.mockReturnValueOnce(of(purchasedItem));

      component.togglePurchased(shoppingItem);
      await stabilize();

      expect(shoppingService.markPurchased).toHaveBeenCalledWith('household-1', 'list-1', 'item-1');
      expect(component.items()).toEqual([purchasedItem]);
      expect(component.isUpdatingItem('item-1')).toBe(false);
    });

    it('should mark a purchased item as pending', async () => {
      const purchasedItem = { ...shoppingItem, purchased: true };

      const pendingItem = { ...shoppingItem, purchased: false };

      shoppingService.markPending.mockReturnValueOnce(of(pendingItem));

      component.togglePurchased(purchasedItem);
      await stabilize();

      expect(shoppingService.markPending).toHaveBeenCalledWith('household-1', 'list-1', 'item-1');
      expect(component.items()).toEqual([pendingItem]);
    });

    it('should remove an item from the pending filter when purchased', async () => {
      const purchasedItem = { ...shoppingItem, purchased: true };

      component.itemFilter.set('PENDING');
      shoppingService.markPurchased.mockReturnValueOnce(of(purchasedItem));

      component.togglePurchased(shoppingItem);
      await stabilize();

      expect(component.items()).toEqual([]);
    });

    it('should expose an error when changing purchase status fails', async () => {
      shoppingService.markPurchased.mockReturnValueOnce(
        throwError(() => new Error('Network error')),
      );

      component.togglePurchased(shoppingItem);
      await stabilize();

      expect(component.itemStatusErrors()).toEqual({
        'item-1': 'No se ha podido actualizar el estado del producto.',
      });
      expect(component.isUpdatingItem('item-1')).toBe(false);
    });

    it('should not send another request while the item is updating', () => {
      component.updatingItemIds.set(new Set(['item-1']));

      component.togglePurchased(shoppingItem);

      expect(shoppingService.markPurchased).not.toHaveBeenCalled();
      expect(shoppingService.markPending).not.toHaveBeenCalled();
    });
  });
});
