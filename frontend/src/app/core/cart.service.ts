import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { ApiService } from './api.service';
import { CartView } from './models';

@Injectable({ providedIn: 'root' })
export class CartService {
  private readonly api = inject(ApiService);
  readonly cart = signal<CartView | null>(null);
  readonly count = computed(() =>
    (this.cart()?.items ?? []).reduce((sum, item) => sum + item.quantity, 0),
  );

  load(): void {
    this.api.get<CartView>('/api/cart').subscribe({
      next: (cart) => this.cart.set(cart),
      error: () => this.cart.set(null),
    });
  }

  add(productId: string, quantity: number): Observable<CartView> {
    return this.api
      .post<CartView>('/api/cart', { productId, quantity })
      .pipe(tap((cart) => this.cart.set(cart)));
  }

  update(productId: string, quantity: number): Observable<CartView> {
    return this.api
      .patch<CartView>('/api/cart/' + productId, { quantity })
      .pipe(tap((cart) => this.cart.set(cart)));
  }

  remove(productId: string): Observable<CartView> {
    return this.api
      .delete<CartView>('/api/cart/' + productId)
      .pipe(tap((cart) => this.cart.set(cart)));
  }

  clear(): Observable<void> {
    return this.api.delete<void>('/api/cart').pipe(tap(() => this.cart.set(null)));
  }

  reset(): void {
    this.cart.set(null);
  }
}

