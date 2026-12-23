import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { toObservable } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { EMPTY, catchError, distinctUntilChanged, finalize, switchMap } from 'rxjs';

import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';

import { UpdateShoppingItemRequest } from '../../data-access/models/shopping-item-request.model';
import { ShoppingItem, ShoppingItemFilter } from '../../data-access/models/shopping-item.model';
import { ShoppingList } from '../../data-access/models/shopping-list.model';
import { ShoppingService } from '../../data-access/services/shopping.service';

@Component({
  selector: 'app-shopping-items',
  standalone: true,
  imports: [ReactiveFormsModule, ButtonModule, InputTextModule],
  templateUrl: './shopping-items.html',
  styleUrl: './shopping-items.scss',
})
export class ShoppingItemsComponent {
  private readonly shoppingService = inject(ShoppingService);
  private readonly formBuilder = inject(FormBuilder);

  // Contexto

  readonly householdId = input.required<string>();
  readonly list = input.required<ShoppingList>();

  // Productos

  readonly items = signal<ShoppingItem[]>([]);
  readonly loadingItems = signal(false);
  readonly itemsError = signal<string | null>(null);

  // Creación y edición

  readonly showCreateItemForm = signal(false);
  readonly savingItem = signal(false);
  readonly createItemError = signal<string | null>(null);

  readonly editingItemId = signal<string | null>(null);
  readonly updatingItem = signal(false);
  readonly updateItemError = signal<string | null>(null);

  // Eliminación

  readonly deletingItemId = signal<string | null>(null);
  readonly deletingItem = signal(false);
  readonly deleteItemError = signal<string | null>(null);

  // Filtros y estados de compra

  readonly itemFilter = signal<ShoppingItemFilter>('ALL');
  readonly updatingItemIds = signal<Set<string>>(new Set());
  readonly itemStatusErrors = signal<Record<string, string>>({});

  // Formularios

  readonly itemForm = this.formBuilder.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(200), Validators.pattern(/\S/)]],
    quantity: ['', [Validators.min(0.01), Validators.max(99999999.99)]],
    unit: ['', Validators.maxLength(30)],
    category: ['', Validators.maxLength(60)],
    note: ['', Validators.maxLength(5000)],
  });

  // Recarga

  private readonly reloadItemsTrigger = signal(0);

  private readonly itemQuery = computed(() => ({
    householdId: this.householdId(),
    listId: this.list().id,
    filter: this.itemFilter(),
    reload: this.reloadItemsTrigger(),
  }));

  constructor() {
    this.loadItems();

    effect(() => {
      this.householdId();
      this.list().id;

      this.items.set([]);
      this.itemsError.set(null);
      this.itemFilter.set('ALL');
      this.resetItemForm();
      this.showCreateItemForm.set(false);
      this.editingItemId.set(null);
      this.deletingItemId.set(null);
      this.createItemError.set(null);
      this.updateItemError.set(null);
      this.deleteItemError.set(null);
      this.itemStatusErrors.set({});
      this.updatingItemIds.set(new Set());
    });
  }

  // Carga de productos

  private loadItems(): void {
    toObservable(this.itemQuery)
      .pipe(
        distinctUntilChanged(
          (previous, current) =>
            previous.householdId === current.householdId &&
            previous.listId === current.listId &&
            previous.filter === current.filter &&
            previous.reload === current.reload,
        ),
        switchMap(({ householdId, listId, filter }) => {
          this.loadingItems.set(false);

          if (!householdId || !listId) {
            this.items.set([]);
            this.itemsError.set(null);
            return EMPTY;
          }

          this.loadingItems.set(true);
          this.itemsError.set(null);

          return this.shoppingService.getItems(householdId, listId, filter).pipe(
            catchError(() => {
              this.itemsError.set('No se han podido cargar los productos.');
              return EMPTY;
            }),
            finalize(() => this.loadingItems.set(false)),
          );
        }),
      )
      .subscribe((items) => this.items.set(items));
  }

  retryLoadItems(): void {
    this.reloadItemsTrigger.update((value) => value + 1);
  }

  // Creación

  openCreateItemForm(): void {
    this.editingItemId.set(null);
    this.createItemError.set(null);
    this.updateItemError.set(null);
    this.resetItemForm();
    this.showCreateItemForm.set(true);
  }

  createItem(): void {
    if (this.itemForm.invalid || this.savingItem()) {
      this.itemForm.markAllAsTouched();
      return;
    }

    const householdId = this.householdId();
    const listId = this.list().id;

    this.savingItem.set(true);
    this.createItemError.set(null);

    this.shoppingService
      .createItem(householdId, listId, this.buildItemRequest())
      .pipe(finalize(() => this.savingItem.set(false)))
      .subscribe({
        next: (item) => {
          this.items.update((items) => [item, ...items]);
          this.showCreateItemForm.set(false);
          this.resetItemForm();
        },
        error: () => {
          this.createItemError.set('No se ha podido añadir el producto. Inténtalo de nuevo.');
        },
      });
  }

  // Edición

  openEditItemForm(item: ShoppingItem): void {
    if (this.savingItem() || this.updatingItem()) {
      return;
    }

    this.createItemError.set(null);
    this.updateItemError.set(null);
    this.editingItemId.set(item.id);
    this.showCreateItemForm.set(true);

    this.itemForm.reset({
      name: item.name,
      quantity: item.quantity?.toString() ?? '',
      unit: item.unit ?? '',
      category: item.category ?? '',
      note: item.note ?? '',
    });
  }

  updateItem(): void {
    if (this.itemForm.invalid || this.updatingItem()) {
      this.itemForm.markAllAsTouched();
      return;
    }

    const householdId = this.householdId();
    const listId = this.list().id;
    const itemId = this.editingItemId();

    if (!itemId) {
      this.updateItemError.set('No se ha podido identificar el producto.');
      return;
    }

    this.updatingItem.set(true);
    this.updateItemError.set(null);

    this.shoppingService
      .updateItem(householdId, listId, itemId, this.buildItemRequest())
      .pipe(finalize(() => this.updatingItem.set(false)))
      .subscribe({
        next: (updatedItem) => {
          this.items.update((items) =>
            items.map((item) => (item.id === updatedItem.id ? updatedItem : item)),
          );

          this.showCreateItemForm.set(false);
          this.editingItemId.set(null);
          this.resetItemForm();
        },
        error: () => {
          this.updateItemError.set('No se ha podido actualizar el producto. Inténtalo de nuevo.');
        },
      });
  }

  // Eliminación

  requestDeleteItem(itemId: string): void {
    this.deleteItemError.set(null);
    this.deletingItemId.set(itemId);
  }

  cancelDeleteItem(): void {
    if (this.deletingItem()) {
      return;
    }

    this.deletingItemId.set(null);
    this.deleteItemError.set(null);
  }

  confirmDeleteItem(item: ShoppingItem): void {
    if (this.deletingItem()) {
      return;
    }

    this.deletingItem.set(true);
    this.deleteItemError.set(null);

    this.shoppingService
      .deleteItem(this.householdId(), this.list().id, item.id)
      .pipe(finalize(() => this.deletingItem.set(false)))
      .subscribe({
        next: () => {
          this.items.update((items) => items.filter((current) => current.id !== item.id));
          this.deletingItemId.set(null);
        },
        error: () => {
          this.deleteItemError.set('No se ha podido eliminar el producto. Inténtalo de nuevo.');
        },
      });
  }

  // Filtros y estados de compra

  setItemFilter(filter: ShoppingItemFilter): void {
    if (this.itemFilter() === filter) {
      return;
    }

    this.itemFilter.set(filter);
  }

  isUpdatingItem(itemId: string): boolean {
    return this.updatingItemIds().has(itemId);
  }

  togglePurchased(item: ShoppingItem): void {
    if (this.isUpdatingItem(item.id)) {
      return;
    }

    const householdId = this.householdId();
    const listId = this.list().id;

    this.updatingItemIds.update((ids) => new Set(ids).add(item.id));

    this.itemStatusErrors.update((errors) => {
      const updated = { ...errors };
      delete updated[item.id];
      return updated;
    });

    const request$ = item.purchased
      ? this.shoppingService.markPending(householdId, listId, item.id)
      : this.shoppingService.markPurchased(householdId, listId, item.id);

    request$
      .pipe(
        finalize(() => {
          this.updatingItemIds.update((ids) => {
            const updated = new Set(ids);
            updated.delete(item.id);
            return updated;
          });
        }),
      )
      .subscribe({
        next: (updatedItem) => {
          if (this.itemFilter() === 'ALL') {
            this.items.update((items) =>
              items.map((current) => (current.id === updatedItem.id ? updatedItem : current)),
            );
          } else {
            this.items.update((items) => items.filter((current) => current.id !== updatedItem.id));
          }
        },
        error: () => {
          this.itemStatusErrors.update((errors) => ({
            ...errors,
            [item.id]: 'No se ha podido actualizar el estado del producto.',
          }));
        },
      });
  }

  // Métodos auxiliares

  cancelCreateItem(): void {
    if (this.savingItem() || this.updatingItem()) {
      return;
    }

    this.showCreateItemForm.set(false);
    this.editingItemId.set(null);
    this.createItemError.set(null);
    this.updateItemError.set(null);
    this.resetItemForm();
  }

  private resetItemForm(): void {
    this.itemForm.reset({
      name: '',
      quantity: '',
      unit: '',
      category: '',
      note: '',
    });
  }

  private buildItemRequest(): UpdateShoppingItemRequest {
    const value = this.itemForm.getRawValue();

    return {
      name: value.name.trim(),
      quantity: value.quantity ? Number(value.quantity) : null,
      unit: value.unit.trim() || null,
      category: value.category.trim() || null,
      note: value.note.trim() || null,
    };
  }
}
