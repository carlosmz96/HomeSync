import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Observable, of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { ShoppingItem } from '../../data-access/models/shopping-item.model';
import { ShoppingList } from '../../data-access/models/shopping-list.model';
import { ShoppingService } from '../../data-access/services/shopping.service';
import { ShoppingItemsComponent } from './shopping-items';

describe('ShoppingItemsComponent', () => {
  let fixture: ComponentFixture<ShoppingItemsComponent>;
  let component: ShoppingItemsComponent;

  let shoppingService: {
    getItems: ReturnType<typeof vi.fn>;
    createItem: ReturnType<typeof vi.fn>;
    updateItem: ReturnType<typeof vi.fn>;
    deleteItem: ReturnType<typeof vi.fn>;
    markPurchased: ReturnType<typeof vi.fn>;
    markPending: ReturnType<typeof vi.fn>;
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
    shoppingService = {
      getItems: vi.fn().mockReturnValue(of([])),
      createItem: vi.fn().mockReturnValue(of(shoppingItem)),
      updateItem: vi.fn().mockReturnValue(of(shoppingItem)),
      deleteItem: vi.fn().mockReturnValue(of(undefined)),
      markPurchased: vi.fn().mockReturnValue(of(shoppingItem)),
      markPending: vi.fn().mockReturnValue(of(shoppingItem)),
    };

    await TestBed.configureTestingModule({
      imports: [ShoppingItemsComponent],
      providers: [
        {
          provide: ShoppingService,
          useValue: shoppingService,
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ShoppingItemsComponent);
    component = fixture.componentInstance;

    fixture.componentRef.setInput('householdId', 'household-1');
    fixture.componentRef.setInput('list', shoppingList);

    await stabilize();
  });

  // Inicialización y carga

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should load items when initialized', () => {
    expect(shoppingService.getItems).toHaveBeenCalledWith('household-1', 'list-1', 'ALL');
  });

  it('should load pending items when selecting the pending filter', async () => {
    component.setItemFilter('PENDING');
    await stabilize();

    expect(shoppingService.getItems).toHaveBeenLastCalledWith('household-1', 'list-1', 'PENDING');
    expect(component.itemFilter()).toBe('PENDING');
  });

  it('should load purchased items when selecting the purchased filter', async () => {
    component.setItemFilter('PURCHASED');
    await stabilize();

    expect(shoppingService.getItems).toHaveBeenLastCalledWith('household-1', 'list-1', 'PURCHASED');
    expect(component.itemFilter()).toBe('PURCHASED');
  });

  it('should not reload items when selecting the current filter', async () => {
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

    component.retryLoadItems();
    await stabilize();

    fixture.componentRef.setInput('list', anotherList);
    await stabilize();

    expect(cancelled).toBe(true);
    expect(shoppingService.getItems).toHaveBeenLastCalledWith('household-1', 'list-2', 'ALL');
  });

  it('should expose an error when loading items fails', async () => {
    shoppingService.getItems.mockReturnValueOnce(throwError(() => new Error('Network error')));

    component.retryLoadItems();
    await stabilize();

    expect(component.itemsError()).toBe('No se han podido cargar los productos.');
    expect(component.loadingItems()).toBe(false);
  });

  // Creación

  describe('createItem', () => {
    beforeEach(() => {
      component.openCreateItemForm();
    });

    it('should create an item and update local state', async () => {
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

    it('should open the create form when clicking the add item button', async () => {
      const button = fixture.nativeElement.querySelector(
        '.shopping-items-toolbar p-button button',
      ) as HTMLButtonElement;

      button.click();
      await stabilize();

      expect(component.showCreateItemForm()).toBe(true);
    });
  });

  // Edición

  describe('updateItem', () => {
    beforeEach(() => {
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

  // Eliminación

  describe('deleteItem', () => {
    beforeEach(() => {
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

  // Estado de compra

  describe('togglePurchased', () => {
    beforeEach(() => {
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
      component.itemFilter.set('PENDING');

      shoppingService.markPurchased.mockReturnValueOnce(of({ ...shoppingItem, purchased: true }));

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
