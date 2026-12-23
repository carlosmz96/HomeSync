export interface ShoppingItem {
  id: string;
  householdId: string;
  shoppingListId: string;
  name: string;
  quantity: number | null;
  unit: string | null;
  category: string | null;
  note: string | null;
  purchased: boolean;
  createdBy: string;
  purchasedBy: string | null;
  createdAt: string;
  updatedAt: string;
  purchasedAt: string | null;
}

export type ShoppingItemFilter = 'ALL' | 'PENDING' | 'PURCHASED';
