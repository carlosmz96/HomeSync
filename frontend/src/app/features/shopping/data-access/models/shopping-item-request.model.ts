export interface CreateShoppingItemRequest {
  name: string;
  quantity?: number | null;
  unit?: string | null;
  category?: string | null;
  note?: string | null;
}

export interface UpdateShoppingItemRequest {
  name: string;
  quantity: number | null;
  unit: string | null;
  category: string | null;
  note: string | null;
}
