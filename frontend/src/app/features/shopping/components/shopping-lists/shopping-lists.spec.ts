import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Observable, of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { ShoppingListsComponent } from './shopping-lists';
import { ShoppingService } from '../../data-access/services/shopping.service';
import { ShoppingList } from '../../data-access/models/shopping-list.model';

describe('ShoppingListsComponent', () => {
  let fixture: ComponentFixture<ShoppingListsComponent>;
  let component: ShoppingListsComponent;

  let shoppingService: {
    getActiveLists: ReturnType<typeof vi.fn>;
    getArchivedLists: ReturnType<typeof vi.fn>;
    createList: ReturnType<typeof vi.fn>;
    renameList: ReturnType<typeof vi.fn>;
    archiveList: ReturnType<typeof vi.fn>;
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

  const archivedList: ShoppingList = {
    ...shoppingList,
    status: 'ARCHIVED',
    archivedAt: '2026-12-22T10:00:00',
  };

  async function stabilize(): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  beforeEach(async () => {
    shoppingService = {
      getActiveLists: vi.fn().mockReturnValue(of([shoppingList])),
      getArchivedLists: vi.fn().mockReturnValue(of([archivedList])),
      createList: vi.fn().mockReturnValue(of(shoppingList)),
      renameList: vi.fn().mockReturnValue(of(shoppingList)),
      archiveList: vi.fn().mockReturnValue(of(undefined)),
      restoreList: vi.fn().mockReturnValue(of(shoppingList)),
    };

    await TestBed.configureTestingModule({
      imports: [ShoppingListsComponent],
      providers: [
        {
          provide: ShoppingService,
          useValue: shoppingService,
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ShoppingListsComponent);
    component = fixture.componentInstance;

    fixture.componentRef.setInput('householdId', 'household-1');

    await stabilize();
  });

  // Inicialización y carga

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should load active lists when a household is selected', () => {
    expect(shoppingService.getActiveLists).toHaveBeenCalledWith('household-1');
    expect(component.lists()).toEqual([shoppingList]);
    expect(component.loading()).toBe(false);
  });

  it('should clear lists when there is no selected household', async () => {
    fixture.componentRef.setInput('householdId', null);

    await stabilize();

    expect(component.lists()).toEqual([]);
    expect(component.error()).toBeNull();
    expect(component.loading()).toBe(false);
  });

  it('should reload lists when the household changes', async () => {
    fixture.componentRef.setInput('householdId', 'household-2');

    await stabilize();

    expect(shoppingService.getActiveLists).toHaveBeenLastCalledWith('household-2');
  });

  it('should expose an error when loading lists fails', async () => {
    shoppingService.getActiveLists.mockReturnValueOnce(
      throwError(() => new Error('Network error')),
    );

    component.retryLoadLists();

    await stabilize();

    expect(component.error()).toBe('No se han podido cargar las listas de compra.');
    expect(component.loading()).toBe(false);
  });

  // Creación

  describe('createList', () => {
    beforeEach(() => {
      component.openCreateForm();
    });

    it('should create a list and update local state', async () => {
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

    it('should expose an error when there is no selected household', async () => {
      fixture.componentRef.setInput('householdId', null);
      await stabilize();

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

  // Renombrado

  describe('renameList', () => {
    beforeEach(() => {
      component.openRenameForm(shoppingList);
    });

    it('should rename a list and update local state', async () => {
      const updatedList = {
        ...shoppingList,
        name: 'Compra mensual',
      };

      shoppingService.renameList.mockReturnValueOnce(of(updatedList));
      component.listForm.controls.name.setValue('Compra mensual');

      component.renameList();
      await stabilize();

      expect(shoppingService.renameList).toHaveBeenCalledWith('household-1', 'list-1', {
        name: 'Compra mensual',
      });
      expect(component.lists()).toContain(updatedList);
      expect(component.showCreateForm()).toBe(false);
      expect(component.editingListId()).toBeNull();
    });

    it('should expose an error when renaming fails', async () => {
      shoppingService.renameList.mockReturnValueOnce(throwError(() => new Error('Network error')));

      component.listForm.controls.name.setValue('Compra mensual');
      component.renameList();
      await stabilize();

      expect(component.updateListError()).toBe(
        'No se ha podido renombrar la lista. Inténtalo de nuevo.',
      );
      expect(component.saving()).toBe(false);
    });
  });

  // Archivado

  describe('archiveList', () => {
    it('should request confirmation before archiving', () => {
      component.requestArchiveList('list-1');

      expect(component.archivingListId()).toBe('list-1');
      expect(component.archiveListError()).toBeNull();
    });

    it('should cancel the archive confirmation', () => {
      component.requestArchiveList('list-1');
      component.cancelArchiveList();

      expect(component.archivingListId()).toBeNull();
    });

    it('should archive a list and remove it from active lists', async () => {
      component.lists.set([shoppingList]);
      component.requestArchiveList('list-1');

      component.confirmArchiveList(shoppingList);
      await stabilize();

      expect(shoppingService.archiveList).toHaveBeenCalledWith('household-1', 'list-1');
      expect(component.lists()).toEqual([]);
      expect(component.archivingListId()).toBeNull();
      expect(component.archivingList()).toBe(false);
    });

    it('should expose an error when archiving fails', async () => {
      shoppingService.archiveList.mockReturnValueOnce(throwError(() => new Error('Network error')));

      component.confirmArchiveList(shoppingList);
      await stabilize();

      expect(component.archiveListError()).toBe(
        'No se ha podido archivar la lista. Inténtalo de nuevo.',
      );
      expect(component.archivingList()).toBe(false);
    });
  });

  // Listas archivadas

  describe('archivedLists', () => {
    it('should load archived lists', async () => {
      component.openArchivedLists();
      await stabilize();

      expect(shoppingService.getArchivedLists).toHaveBeenCalledWith('household-1');
      expect(component.archivedLists()).toEqual([archivedList]);
      expect(component.showArchivedLists()).toBe(true);
      expect(component.loadingArchivedLists()).toBe(false);
    });

    it('should expose an error when loading archived lists fails', async () => {
      shoppingService.getArchivedLists.mockReturnValueOnce(
        throwError(() => new Error('Network error')),
      );

      component.openArchivedLists();
      await stabilize();

      expect(component.archivedListsError()).toBe('No se han podido cargar las listas archivadas.');
      expect(component.loadingArchivedLists()).toBe(false);
    });

    it('should return to active lists', () => {
      component.showArchivedLists.set(true);
      component.archivedLists.set([archivedList]);

      component.backToActiveLists();

      expect(component.showArchivedLists()).toBe(false);
      expect(component.archivedLists()).toEqual([]);
      expect(component.archivedListsError()).toBeNull();
    });
  });

  // Restauración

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
    });

    it('should expose an error when restoring fails', async () => {
      shoppingService.restoreList.mockReturnValueOnce(throwError(() => new Error('Network error')));

      component.restoreList(archivedList);
      await stabilize();

      expect(component.restoreListError()).toBe(
        'No se ha podido restaurar la lista. Inténtalo de nuevo.',
      );
      expect(component.restoreListErrorId()).toBe('list-1');
      expect(component.restoringList()).toBe(false);
    });

    it('should not restore another list while a restoration is in progress', () => {
      component.restoringList.set(true);

      component.restoreList(archivedList);

      expect(shoppingService.restoreList).not.toHaveBeenCalled();
    });

    it('should expose an error when there is no selected household', async () => {
      fixture.componentRef.setInput('householdId', null);
      await stabilize();

      component.restoreList(archivedList);

      expect(shoppingService.restoreList).not.toHaveBeenCalled();
      expect(component.restoreListError()).toBe('No se ha podido identificar el hogar.');
    });
  });

  // Selección

  it('should emit the selected list to the parent', () => {
    const selectionSpy = vi.fn();

    component.listSelected.subscribe(selectionSpy);

    component.openList(shoppingList);

    expect(selectionSpy).toHaveBeenCalledWith(shoppingList);
  });
});
