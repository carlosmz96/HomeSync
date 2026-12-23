import { Component, effect, inject, signal } from '@angular/core';

import { HouseholdService } from '../../../households/data-access/services/household.service';
import { ShoppingItemsComponent } from '../../components/shopping-items/shopping-items';
import { ShoppingListsComponent } from '../../components/shopping-lists/shopping-lists';
import { ShoppingList } from '../../data-access/models/shopping-list.model';

@Component({
  selector: 'app-shopping',
  standalone: true,
  imports: [ShoppingListsComponent, ShoppingItemsComponent],
  templateUrl: './shopping.html',
  styleUrl: './shopping.scss',
})
export class ShoppingComponent {
  private readonly householdService = inject(HouseholdService);

  readonly selectedHousehold = this.householdService.selectedHousehold;
  readonly selectedList = signal<ShoppingList | null>(null);

  constructor() {
    effect(() => {
      this.selectedHousehold();
      this.selectedList.set(null);
    });
  }

  openList(list: ShoppingList): void {
    this.selectedList.set(list);
  }

  backToLists(): void {
    this.selectedList.set(null);
  }
}
