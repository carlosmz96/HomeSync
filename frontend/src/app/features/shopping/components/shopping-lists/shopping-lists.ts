import { DatePipe } from '@angular/common';
import { Component, effect, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';

import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';

import { ShoppingList } from '../../data-access/models/shopping-list.model';
import { ShoppingService } from '../../data-access/services/shopping.service';

@Component({
  selector: 'app-shopping-lists',
  standalone: true,
  imports: [DatePipe, ReactiveFormsModule, ButtonModule, InputTextModule],
  templateUrl: './shopping-lists.html',
  styleUrl: './shopping-lists.scss',
})
export class ShoppingListsComponent {
  private readonly shoppingService = inject(ShoppingService);
  private readonly formBuilder = inject(FormBuilder);

  // Comunicación con el componente padre
  readonly householdId = input.required<string | null>();
  readonly listSelected = output<ShoppingList>();

  // Estado de las listas activas
  readonly lists = signal<ShoppingList[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  // Creación y edición
  readonly showCreateForm = signal(false);
  readonly saving = signal(false);
  readonly createError = signal<string | null>(null);
  readonly editingListId = signal<string | null>(null);
  readonly updateListError = signal<string | null>(null);

  // Archivado
  readonly archivingListId = signal<string | null>(null);
  readonly archivingList = signal(false);
  readonly archiveListError = signal<string | null>(null);

  // Listas archivadas
  readonly archivedLists = signal<ShoppingList[]>([]);
  readonly showArchivedLists = signal(false);
  readonly loadingArchivedLists = signal(false);
  readonly archivedListsError = signal<string | null>(null);

  // Restauración
  readonly restoringListId = signal<string | null>(null);
  readonly restoringList = signal(false);
  readonly restoreListError = signal<string | null>(null);
  readonly restoreListErrorId = signal<string | null>(null);

  // Control de recarga
  private readonly reloadTrigger = signal(0);

  readonly listForm = this.formBuilder.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(120), Validators.pattern(/\S/)]],
  });

  constructor() {
    this.loadLists();
  }

  // Carga de listas activas

  private loadLists(): void {
    effect((onCleanup) => {
      const householdId = this.householdId();
      this.reloadTrigger();

      this.lists.set([]);
      this.archivedLists.set([]);
      this.showArchivedLists.set(false);
      this.showCreateForm.set(false);
      this.editingListId.set(null);

      if (!householdId) {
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

  retryLoadLists(): void {
    this.reloadTrigger.update((value) => value + 1);
  }

  // Creación y edición

  openCreateForm(): void {
    this.editingListId.set(null);
    this.createError.set(null);
    this.updateListError.set(null);
    this.listForm.reset({ name: '' });
    this.showCreateForm.set(true);
  }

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

  createList(): void {
    if (this.listForm.invalid || this.saving()) {
      this.listForm.markAllAsTouched();
      return;
    }

    const householdId = this.householdId();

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
          this.listForm.reset({ name: '' });
        },
        error: () => {
          this.createError.set('No se ha podido crear la lista. Inténtalo de nuevo.');
        },
      });
  }

  openRenameForm(list: ShoppingList): void {
    this.editingListId.set(list.id);
    this.updateListError.set(null);
    this.createError.set(null);
    this.listForm.reset({ name: list.name });
    this.showCreateForm.set(true);
  }

  renameList(): void {
    if (this.listForm.invalid || this.saving()) {
      this.listForm.markAllAsTouched();
      return;
    }

    const householdId = this.householdId();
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

  // Archivado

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

    const householdId = this.householdId();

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

  // Consulta de listas archivadas

  openArchivedLists(): void {
    const householdId = this.householdId();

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

  // Restauración

  restoreList(list: ShoppingList): void {
    if (this.restoringList()) {
      return;
    }

    const householdId = this.householdId();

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

  // Selección

  openList(list: ShoppingList): void {
    this.listSelected.emit(list);
  }
}
