export type ShoppingListStatus = 'ACTIVE' | 'ARCHIVED';

export interface ShoppingList {
  id: string;
  householdId: string;
  createdBy: string;
  name: string;
  status: ShoppingListStatus;
  createdAt: string;
  updatedAt: string;
  archivedAt: string | null;
}
