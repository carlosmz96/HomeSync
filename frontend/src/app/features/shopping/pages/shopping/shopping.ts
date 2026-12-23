import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { toObservable } from '@angular/core/rxjs-interop';
import { EMPTY, catchError, distinctUntilChanged, finalize, switchMap } from 'rxjs';

import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';

import { HouseholdService } from '../../../households/data-access/services/household.service';
import { ShoppingItem, ShoppingItemFilter } from '../../data-access/models/shopping-item.model';
import { ShoppingList } from '../../data-access/models/shopping-list.model';
import { ShoppingService } from '../../data-access/services/shopping.service';
import { UpdateShoppingItemRequest } from '../../data-access/models/shopping-item-request.model';

@Component({
  selector: 'app-shopping',
  standalone: true,
  imports: [DatePipe, ReactiveFormsModule, ButtonModule, InputTextModule],
  templateUrl: './shopping.html',
  styleUrl: './shopping.scss',
})
export class ShoppingComponent {
  // ---------------------------------------------------------------------------
  // Dependencias
  // ---------------------------------------------------------------------------

  private readonly shoppingService = inject(ShoppingService);
  private readonly householdService = inject(HouseholdService);
  private readonly formBuilder = inject(FormBuilder);

  // ---------------------------------------------------------------------------
  // Contexto del hogar
  // ---------------------------------------------------------------------------

  readonly selectedHousehold = this.householdService.selectedHousehold;

  // ---------------------------------------------------------------------------
  // Estado: listas de compra
  // ---------------------------------------------------------------------------

  readonly lists = signal<ShoppingList[]>([]);
  readonly selectedList = signal<ShoppingList | null>(null);

  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  readonly showCreateForm = signal(false);
  readonly saving = signal(false);
  readonly createError = signal<string | null>(null);

  readonly editingListId = signal<string | null>(null);
  readonly updateListError = signal<string | null>(null);

  readonly archivingListId = signal<string | null>(null);
  readonly archivingList = signal(false);
  readonly archiveListError = signal<string | null>(null);

  readonly restoringListId = signal<string | null>(null);
  readonly restoringList = signal(false);
  readonly restoreListError = signal<string | null>(null);
  readonly restoreListErrorId = signal<string | null>(null);

  readonly archivedLists = signal<ShoppingList[]>([]);
  readonly showArchivedLists = signal(false);
  readonly loadingArchivedLists = signal(false);
  readonly archivedListsError = signal<string | null>(null);

  // ---------------------------------------------------------------------------
  // Estado: productos
  // ---------------------------------------------------------------------------

  readonly items = signal<ShoppingItem[]>([]);
  readonly loadingItems = signal(false);
  readonly itemsError = signal<string | null>(null);

  // Creación
  readonly showCreateItemForm = signal(false);
  readonly savingItem = signal(false);
  readonly createItemError = signal<string | null>(null);

  // Edición
  readonly editingItemId = signal<string | null>(null);
  readonly updatingItem = signal(false);
  readonly updateItemError = signal<string | null>(null);

  // Eliminación
  readonly deletingItemId = signal<string | null>(null);
  readonly deletingItem = signal(false);
  readonly deleteItemError = signal<string | null>(null);

  // ---------------------------------------------------------------------------
  // Estado: filtros y cambios de compra
  // ---------------------------------------------------------------------------

  readonly itemFilter = signal<ShoppingItemFilter>('ALL');

  readonly updatingItemIds = signal<Set<string>>(new Set());
  readonly itemStatusErrors = signal<Record<string, string>>({});

  // ---------------------------------------------------------------------------
  // Formularios
  // ---------------------------------------------------------------------------

  readonly listForm = this.formBuilder.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(120), Validators.pattern(/\S/)]],
  });

  readonly itemForm = this.formBuilder.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(200), Validators.pattern(/\S/)]],
    quantity: ['', [Validators.min(0.01), Validators.max(99999999.99)]],
    unit: ['', Validators.maxLength(30)],
    category: ['', Validators.maxLength(60)],
    note: ['', Validators.maxLength(5000)],
  });

  // ---------------------------------------------------------------------------
  // Control de recarga
  // ---------------------------------------------------------------------------

  private readonly reloadTrigger = signal(0);

  /**
   * Permite forzar una nueva carga de productos.
   */
  private readonly reloadItemsTrigger = signal(0);

  /**
   * Parámetros que determinan qué productos deben cargarse.
   *
   * Al cambiar cualquiera de ellos, se cancela la petición anterior
   * y se inicia una nueva.
   */
  private readonly itemQuery = computed(() => ({
    householdId: this.selectedHousehold()?.id,
    listId: this.selectedList()?.id,
    filter: this.itemFilter(),
    reload: this.reloadItemsTrigger(),
  }));

  constructor() {
    this.loadLists();
    this.loadItems();
  }

  // ---------------------------------------------------------------------------
  // CARGA DE DATOS
  // ---------------------------------------------------------------------------

  /**
   * Carga las listas activas del hogar seleccionado.
   *
   * El effect reacciona tanto a los cambios de hogar como a las recargas
   * solicitadas manualmente.
   *
   * La suscripción se cancela cuando cambia el contexto del hogar.
   */
  private loadLists(): void {
    effect((onCleanup) => {
      const householdId = this.selectedHousehold()?.id;
      this.reloadTrigger();

      this.selectedList.set(null);
      this.items.set([]);
      this.itemsError.set(null);

      if (!householdId) {
        this.lists.set([]);
        this.loading.set(false);
        this.error.set(null);
        return;
      }

      this.loading.set(true);
      this.error.set(null);

      const subscription = this.shoppingService
        .getActiveLists(householdId)
        .pipe(finalize(() => this.loading.set(false)))
        .subscribe({
          next: (lists) => this.lists.set(lists),
          error: () => {
            this.error.set('No se han podido cargar las listas de compra.');
          },
        });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  /**
   * Solicita nuevamente las listas del hogar.
   */
  retryLoadLists(): void {
    this.reloadTrigger.update((value) => value + 1);
  }

  /**
   * Mantiene sincronizados los productos con el hogar, lista y filtro actuales.
   *
   * switchMap cancela automáticamente la petición anterior cuando cambia
   * cualquiera de los parámetros de consulta.
   */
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
          if (!householdId || !listId) {
            this.items.set([]);
            this.loadingItems.set(false);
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

  /**
   * Fuerza una nueva consulta de los productos actuales.
   */
  retryLoadItems(): void {
    this.reloadItemsTrigger.update((value) => value + 1);
  }

  // ---------------------------------------------------------------------------
  // GESTIÓN DE LISTAS
  // ---------------------------------------------------------------------------

  /**
   * Abre el formulario de creación de listas.
   */
  openCreateForm(): void {
    this.editingListId.set(null);
    this.createError.set(null);
    this.updateListError.set(null);
    this.listForm.reset({ name: '' });
    this.showCreateForm.set(true);
  }

  /**
   * Cancela la creación de una lista.
   */
  cancelCreate(): void {
    if (this.saving()) {
      return;
    }

    this.showCreateForm.set(false);
    this.editingListId.set(null);
    this.createError.set(null);
    this.updateListError.set(null);
    this.listForm.reset({ name: '' });
  }

  /**
   * Crea una lista y actualiza el estado local sin volver a consultar el backend.
   */
  createList(): void {
    if (this.listForm.invalid || this.saving()) {
      this.listForm.markAllAsTouched();
      return;
    }

    const householdId = this.selectedHousehold()?.id;

    if (!householdId) {
      this.createError.set('No hay ningún hogar seleccionado.');
      return;
    }

    const name = this.listForm.controls.name.value.trim();

    this.saving.set(true);
    this.createError.set(null);

    this.shoppingService
      .createList(householdId, { name })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (list) => {
          this.lists.update((lists) => [list, ...lists]);
          this.showCreateForm.set(false);
          this.createError.set(null);
          this.listForm.reset({ name: '' });
        },
        error: () => {
          this.createError.set('No se ha podido crear la lista. Inténtalo de nuevo.');
        },
      });
  }

  /**
   * Abre una lista y carga sus productos.
   */
  openList(list: ShoppingList): void {
    this.items.set([]);
    this.itemsError.set(null);
    this.itemFilter.set('ALL');
    this.showCreateItemForm.set(false);
    this.selectedList.set(list);
  }

  /**
   * Vuelve al listado de listas de compra.
   */
  backToLists(): void {
    this.selectedList.set(null);
    this.items.set([]);
    this.itemsError.set(null);
    this.showCreateItemForm.set(false);
    this.showArchivedLists.set(false);
  }

  openRenameForm(list: ShoppingList): void {
    this.editingListId.set(list.id);
    this.updateListError.set(null);
    this.listForm.reset({ name: list.name });
    this.showCreateForm.set(true);
  }

  renameList(): void {
    if (this.listForm.invalid || this.saving()) {
      this.listForm.markAllAsTouched();
      return;
    }

    const householdId = this.selectedHousehold()?.id;
    const listId = this.editingListId();

    if (!householdId || !listId) {
      this.updateListError.set('No se ha podido identificar la lista.');
      return;
    }

    const name = this.listForm.controls.name.value.trim();

    this.saving.set(true);
    this.updateListError.set(null);

    this.shoppingService
      .renameList(householdId, listId, { name })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (updatedList) => {
          this.lists.update((lists) =>
            lists.map((list) => (list.id === updatedList.id ? updatedList : list)),
          );

          this.showCreateForm.set(false);
          this.editingListId.set(null);
          this.listForm.reset({ name: '' });
        },
        error: () => {
          this.updateListError.set('No se ha podido renombrar la lista. Inténtalo de nuevo.');
        },
      });
  }

  requestArchiveList(listId: string): void {
    this.archiveListError.set(null);
    this.archivingListId.set(listId);
  }

  cancelArchiveList(): void {
    if (this.archivingList()) {
      return;
    }

    this.archivingListId.set(null);
    this.archiveListError.set(null);
  }

  confirmArchiveList(list: ShoppingList): void {
    if (this.archivingList()) {
      return;
    }

    const householdId = this.selectedHousehold()?.id;

    if (!householdId) {
      this.archiveListError.set('No se ha podido identificar el hogar.');
      return;
    }

    this.archivingList.set(true);
    this.archiveListError.set(null);

    this.shoppingService
      .archiveList(householdId, list.id)
      .pipe(finalize(() => this.archivingList.set(false)))
      .subscribe({
        next: () => {
          this.lists.update((lists) => lists.filter((current) => current.id !== list.id));
          this.archivingListId.set(null);
        },
        error: () => {
          this.archiveListError.set('No se ha podido archivar la lista. Inténtalo de nuevo.');
        },
      });
  }

  openArchivedLists(): void {
    const householdId = this.selectedHousehold()?.id;

    if (!householdId) {
      return;
    }

    this.showArchivedLists.set(true);
    this.loadingArchivedLists.set(true);
    this.archivedListsError.set(null);

    this.shoppingService
      .getArchivedLists(householdId)
      .pipe(finalize(() => this.loadingArchivedLists.set(false)))
      .subscribe({
        next: (lists) => this.archivedLists.set(lists),
        error: () => {
          this.archivedListsError.set('No se han podido cargar las listas archivadas.');
        },
      });
  }

  backToActiveLists(): void {
    this.showArchivedLists.set(false);
    this.archivedListsError.set(null);
    this.archivedLists.set([]);
  }

  retryLoadArchivedLists(): void {
    this.openArchivedLists();
  }

  /**
   * Restaura una lista archivada y actualiza ambos listados.
   */
  restoreList(list: ShoppingList): void {
    if (this.restoringList()) {
      return;
    }

    const householdId = this.selectedHousehold()?.id;

    if (!householdId) {
      this.restoreListError.set('No se ha podido identificar el hogar.');
      return;
    }

    this.restoringListId.set(list.id);
    this.restoringList.set(true);
    this.restoreListError.set(null);
    this.restoreListErrorId.set(list.id);

    this.shoppingService
      .restoreList(householdId, list.id)
      .pipe(
        finalize(() => {
          this.restoringList.set(false);
          this.restoringListId.set(null);
        }),
      )
      .subscribe({
        next: (restoredList) => {
          this.archivedLists.update((lists) =>
            lists.filter((current) => current.id !== restoredList.id),
          );

          this.lists.update((lists) => [restoredList, ...lists]);
        },
        error: () => {
          this.restoreListError.set('No se ha podido restaurar la lista. Inténtalo de nuevo.');
        },
      });
  }

  // ---------------------------------------------------------------------------
  // GESTIÓN DE PRODUCTOS: CREACIÓN
  // ---------------------------------------------------------------------------

  /**
   * Abre el formulario en modo creación.
   */
  openCreateItemForm(): void {
    this.editingItemId.set(null);
    this.createItemError.set(null);
    this.updateItemError.set(null);
    this.resetItemForm();
    this.showCreateItemForm.set(true);
  }

  /**
   * Crea un producto en la lista seleccionada.
   */
  createItem(): void {
    if (this.itemForm.invalid || this.savingItem()) {
      this.itemForm.markAllAsTouched();
      return;
    }

    const householdId = this.selectedHousehold()?.id;
    const listId = this.selectedList()?.id;

    if (!householdId || !listId) {
      this.createItemError.set('No se ha podido identificar la lista.');
      return;
    }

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

  // ---------------------------------------------------------------------------
  // GESTIÓN DE PRODUCTOS: EDICIÓN
  // ---------------------------------------------------------------------------

  /**
   * Abre el formulario con los datos del producto seleccionado.
   */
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

  /**
   * Actualiza un producto y sincroniza el resultado con el estado local.
   */
  updateItem(): void {
    if (this.itemForm.invalid || this.updatingItem()) {
      this.itemForm.markAllAsTouched();
      return;
    }

    const householdId = this.selectedHousehold()?.id;
    const listId = this.selectedList()?.id;
    const itemId = this.editingItemId();

    if (!householdId || !listId || !itemId) {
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

  // ---------------------------------------------------------------------------
  // GESTIÓN DE PRODUCTOS: ELIMINACIÓN
  // ---------------------------------------------------------------------------

  /**
   * Solicita confirmación antes de eliminar un producto.
   */
  requestDeleteItem(itemId: string): void {
    this.deleteItemError.set(null);
    this.deletingItemId.set(itemId);
  }

  /**
   * Cancela la eliminación del producto.
   */
  cancelDeleteItem(): void {
    if (this.deletingItem()) {
      return;
    }

    this.deletingItemId.set(null);
    this.deleteItemError.set(null);
  }

  /**
   * Elimina el producto y actualiza la lista local.
   */
  confirmDeleteItem(item: ShoppingItem): void {
    if (this.deletingItem()) {
      return;
    }

    const householdId = this.selectedHousehold()?.id;
    const listId = this.selectedList()?.id;

    if (!householdId || !listId) {
      return;
    }

    this.deletingItem.set(true);
    this.deleteItemError.set(null);

    this.shoppingService
      .deleteItem(householdId, listId, item.id)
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

  // ---------------------------------------------------------------------------
  // FILTROS Y ESTADOS DE COMPRA
  // ---------------------------------------------------------------------------

  /**
   * Cambia el filtro y vuelve a consultar los productos al backend.
   */
  setItemFilter(filter: ShoppingItemFilter): void {
    if (this.itemFilter() === filter) {
      return;
    }

    this.itemFilter.set(filter);
  }

  /**
   * Comprueba si un producto está actualizando su estado de compra.
   */
  isUpdatingItem(itemId: string): boolean {
    return this.updatingItemIds().has(itemId);
  }

  /**
   * Alterna un producto entre comprado y pendiente.
   *
   * En el filtro ALL se actualiza el producto directamente.
   * En filtros específicos se elimina de la vista si deja de cumplir el filtro.
   */
  togglePurchased(item: ShoppingItem): void {
    if (this.isUpdatingItem(item.id)) {
      return;
    }

    const householdId = this.selectedHousehold()?.id;
    const listId = this.selectedList()?.id;

    if (!householdId || !listId) {
      return;
    }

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

  // ---------------------------------------------------------------------------
  // MÉTODOS AUXILIARES
  // ---------------------------------------------------------------------------

  /**
   * Cierra y restablece el formulario de productos.
   */
  private resetItemForm(): void {
    this.itemForm.reset({
      name: '',
      quantity: '',
      unit: '',
      category: '',
      note: '',
    });
  }

  /**
   * Cancela la creación o edición del producto y limpia el formulario.
   */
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

  /**
   * Convierte los datos del formulario al formato esperado por el backend.
   *
   * Centraliza la normalización de campos opcionales y la conversión
   * de cantidad para evitar duplicar lógica entre creación y edición.
   */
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
