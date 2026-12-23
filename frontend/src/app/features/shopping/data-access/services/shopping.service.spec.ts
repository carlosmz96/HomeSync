import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_CONFIG } from '../../../../core/config/api.config';

import { ShoppingList } from '../models/shopping-list.model';
import { ShoppingItem } from '../models/shopping-item.model';

import { ShoppingService } from './shopping.service';

describe('ShoppingService', () => {
  let service: ShoppingService;
  let httpTestingController: HttpTestingController;

  const apiUrl = `${API_CONFIG.baseUrl}/households`;

  const householdId = 'household-1';
  const listId = 'list-1';
  const itemId = 'item-1';

  const listsUrl = `${apiUrl}/${householdId}/shopping-lists`;
  const listUrl = `${listsUrl}/${listId}`;
  const itemsUrl = `${listUrl}/items`;

  const mockList: ShoppingList = {
    id: listId,
    householdId,
    createdBy: 'user-1',
    name: 'Compra semanal',
    status: 'ACTIVE',
    createdAt: '2026-12-20T10:00:00+01:00',
    updatedAt: '2026-12-20T10:00:00+01:00',
    archivedAt: null,
  };

  const mockItem: ShoppingItem = {
    id: itemId,
    householdId,
    shoppingListId: listId,
    name: 'Leche',
    quantity: 2,
    unit: 'litros',
    category: 'Lácteos',
    note: null,
    purchased: false,
    createdBy: 'user-1',
    purchasedBy: null,
    createdAt: '2026-12-20T10:00:00+01:00',
    updatedAt: '2026-12-20T10:00:00+01:00',
    purchasedAt: null,
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), ShoppingService],
    });

    service = TestBed.inject(ShoppingService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  // ---------------------------------------------------------------------------
  // Shopping lists
  // ---------------------------------------------------------------------------

  it('should get active lists', () => {
    let result: ShoppingList[] | undefined;

    service.getActiveLists(householdId).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(listsUrl);

    expect(request.request.method).toBe('GET');

    request.flush([mockList]);

    expect(result).toEqual([mockList]);
  });

  it('should get archived lists', () => {
    const archivedList: ShoppingList = {
      ...mockList,
      status: 'ARCHIVED',
      archivedAt: '2026-12-21T10:00:00+01:00',
    };

    let result: ShoppingList[] | undefined;

    service.getArchivedLists(householdId).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${listsUrl}/archived`);

    expect(request.request.method).toBe('GET');

    request.flush([archivedList]);

    expect(result).toEqual([archivedList]);
  });

  it('should get a list by id', () => {
    let result: ShoppingList | undefined;

    service.getList(householdId, listId).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(listUrl);

    expect(request.request.method).toBe('GET');

    request.flush(mockList);

    expect(result).toEqual(mockList);
  });

  it('should create a list', () => {
    const requestBody = { name: 'Compra semanal' };

    let result: ShoppingList | undefined;

    service.createList(householdId, requestBody).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(listsUrl);

    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(requestBody);

    request.flush(mockList);

    expect(result).toEqual(mockList);
  });

  it('should rename a list', () => {
    const requestBody = { name: 'Compra mensual' };

    let result: ShoppingList | undefined;

    service.renameList(householdId, listId, requestBody).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(listUrl);

    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual(requestBody);

    request.flush({
      ...mockList,
      name: requestBody.name,
    });

    expect(result?.name).toBe(requestBody.name);
  });

  it('should archive a list', () => {
    service.archiveList(householdId, listId).subscribe();

    const request = httpTestingController.expectOne(listUrl);

    expect(request.request.method).toBe('DELETE');

    request.flush(null);
  });

  it('should restore an archived list', () => {
    const restoredList: ShoppingList = {
      ...mockList,
      status: 'ACTIVE',
      archivedAt: null,
    };

    let result: ShoppingList | undefined;

    service.restoreList(householdId, listId).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${listUrl}/restore`);

    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({});

    request.flush(restoredList);

    expect(result).toEqual(restoredList);
  });

  it('should reuse a list', () => {
    const reusedList: ShoppingList = {
      ...mockList,
      id: 'list-2',
    };

    let result: ShoppingList | undefined;

    service.reuseList(householdId, listId).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${listUrl}/reuse`);

    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({});

    request.flush(reusedList);

    expect(result).toEqual(reusedList);
  });

  // ---------------------------------------------------------------------------
  // Shopping items
  // ---------------------------------------------------------------------------

  it('should get all items by default', () => {
    let result: ShoppingItem[] | undefined;

    service.getItems(householdId, listId).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(
      (req) => req.url === itemsUrl && req.params.get('filter') === 'ALL',
    );

    expect(request.request.method).toBe('GET');

    request.flush([mockItem]);

    expect(result).toEqual([mockItem]);
  });

  it('should get pending items', () => {
    let result: ShoppingItem[] | undefined;

    service.getItems(householdId, listId, 'PENDING').subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(
      (req) => req.url === itemsUrl && req.params.get('filter') === 'PENDING',
    );

    expect(request.request.method).toBe('GET');

    request.flush([mockItem]);

    expect(result).toEqual([mockItem]);
  });

  it('should get purchased items', () => {
    const purchasedItem: ShoppingItem = {
      ...mockItem,
      purchased: true,
      purchasedBy: 'user-2',
      purchasedAt: '2026-12-21T12:00:00+01:00',
    };

    let result: ShoppingItem[] | undefined;

    service.getItems(householdId, listId, 'PURCHASED').subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(
      (req) => req.url === itemsUrl && req.params.get('filter') === 'PURCHASED',
    );

    expect(request.request.method).toBe('GET');

    request.flush([purchasedItem]);

    expect(result).toEqual([purchasedItem]);
  });

  it('should create an item', () => {
    const requestBody = {
      name: 'Leche',
      quantity: 2,
      unit: 'litros',
      category: 'Lácteos',
      note: null,
    };

    let result: ShoppingItem | undefined;

    service.createItem(householdId, listId, requestBody).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(itemsUrl);

    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(requestBody);

    request.flush(mockItem);

    expect(result).toEqual(mockItem);
  });

  it('should update an item', () => {
    const requestBody = {
      name: 'Leche entera',
      quantity: 3,
      unit: 'litros',
      category: 'Lácteos',
      note: 'Sin lactosa',
    };

    let result: ShoppingItem | undefined;

    service.updateItem(householdId, listId, itemId, requestBody).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${itemsUrl}/${itemId}`);

    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual(requestBody);

    request.flush({
      ...mockItem,
      ...requestBody,
    });

    expect(result?.name).toBe(requestBody.name);
    expect(result?.note).toBe(requestBody.note);
  });

  it('should mark an item as purchased', () => {
    const purchasedItem: ShoppingItem = {
      ...mockItem,
      purchased: true,
      purchasedBy: 'user-1',
      purchasedAt: '2026-12-21T12:00:00+01:00',
    };

    let result: ShoppingItem | undefined;

    service.markPurchased(householdId, listId, itemId).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${itemsUrl}/${itemId}/purchase`);

    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({});

    request.flush(purchasedItem);

    expect(result).toEqual(purchasedItem);
  });

  it('should mark an item as pending', () => {
    let result: ShoppingItem | undefined;

    service.markPending(householdId, listId, itemId).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${itemsUrl}/${itemId}/pending`);

    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({});

    request.flush(mockItem);

    expect(result).toEqual(mockItem);
  });

  it('should delete an item', () => {
    service.deleteItem(householdId, listId, itemId).subscribe();

    const request = httpTestingController.expectOne(`${itemsUrl}/${itemId}`);

    expect(request.request.method).toBe('DELETE');

    request.flush(null);
  });
});
