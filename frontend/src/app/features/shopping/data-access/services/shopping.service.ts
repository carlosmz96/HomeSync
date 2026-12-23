import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_CONFIG } from '../../../../core/config/api.config';

import { ShoppingList } from '../models/shopping-list.model';
import { ShoppingItem, ShoppingItemFilter } from '../models/shopping-item.model';

import {
  CreateShoppingListRequest,
  UpdateShoppingListRequest,
} from '../models/shopping-list-request.model';

import {
  CreateShoppingItemRequest,
  UpdateShoppingItemRequest,
} from '../models/shopping-item-request.model';

@Injectable({
  providedIn: 'root',
})
export class ShoppingService {
  private readonly http = inject(HttpClient);

  private readonly apiUrl = `${API_CONFIG.baseUrl}/households`;

  // ---------------------------------------------------------------------------
  // Shopping lists
  // ---------------------------------------------------------------------------

  getActiveLists(householdId: string): Observable<ShoppingList[]> {
    return this.http.get<ShoppingList[]>(this.getListsUrl(householdId));
  }

  getArchivedLists(householdId: string): Observable<ShoppingList[]> {
    return this.http.get<ShoppingList[]>(`${this.getListsUrl(householdId)}/archived`);
  }

  getList(householdId: string, listId: string): Observable<ShoppingList> {
    return this.http.get<ShoppingList>(this.getListUrl(householdId, listId));
  }

  createList(householdId: string, request: CreateShoppingListRequest): Observable<ShoppingList> {
    return this.http.post<ShoppingList>(this.getListsUrl(householdId), request);
  }

  renameList(
    householdId: string,
    listId: string,
    request: UpdateShoppingListRequest,
  ): Observable<ShoppingList> {
    return this.http.patch<ShoppingList>(this.getListUrl(householdId, listId), request);
  }

  archiveList(householdId: string, listId: string): Observable<void> {
    return this.http.delete<void>(this.getListUrl(householdId, listId));
  }

  restoreList(householdId: string, listId: string): Observable<ShoppingList> {
    return this.http.post<ShoppingList>(`${this.getListUrl(householdId, listId)}/restore`, {});
  }

  reuseList(householdId: string, listId: string): Observable<ShoppingList> {
    return this.http.post<ShoppingList>(`${this.getListUrl(householdId, listId)}/reuse`, {});
  }

  // ---------------------------------------------------------------------------
  // Shopping items
  // ---------------------------------------------------------------------------

  getItems(
    householdId: string,
    listId: string,
    filter: ShoppingItemFilter = 'ALL',
  ): Observable<ShoppingItem[]> {
    return this.http.get<ShoppingItem[]>(this.getItemsUrl(householdId, listId), {
      params: { filter },
    });
  }

  createItem(
    householdId: string,
    listId: string,
    request: CreateShoppingItemRequest,
  ): Observable<ShoppingItem> {
    return this.http.post<ShoppingItem>(this.getItemsUrl(householdId, listId), request);
  }

  updateItem(
    householdId: string,
    listId: string,
    itemId: string,
    request: UpdateShoppingItemRequest,
  ): Observable<ShoppingItem> {
    return this.http.patch<ShoppingItem>(
      `${this.getItemsUrl(householdId, listId)}/${itemId}`,
      request,
    );
  }

  markPurchased(householdId: string, listId: string, itemId: string): Observable<ShoppingItem> {
    return this.http.patch<ShoppingItem>(
      `${this.getItemsUrl(householdId, listId)}/${itemId}/purchase`,
      {},
    );
  }

  markPending(householdId: string, listId: string, itemId: string): Observable<ShoppingItem> {
    return this.http.patch<ShoppingItem>(
      `${this.getItemsUrl(householdId, listId)}/${itemId}/pending`,
      {},
    );
  }

  deleteItem(householdId: string, listId: string, itemId: string): Observable<void> {
    return this.http.delete<void>(`${this.getItemsUrl(householdId, listId)}/${itemId}`);
  }

  // ---------------------------------------------------------------------------
  // URL builders
  // ---------------------------------------------------------------------------

  private getListsUrl(householdId: string): string {
    return `${this.apiUrl}/${householdId}/shopping-lists`;
  }

  private getListUrl(householdId: string, listId: string): string {
    return `${this.getListsUrl(householdId)}/${listId}`;
  }

  private getItemsUrl(householdId: string, listId: string): string {
    return `${this.getListUrl(householdId, listId)}/items`;
  }
}
