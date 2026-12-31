import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { CartService } from '../core/cart.service';
import { apiError, money } from '../core/format';
import { MATERIAL_IMPORTS } from '../core/material';
import { CreateOrderResult, TermsInfo } from '../core/models';

@Component({
  selector: 'app-cart-page',
  imports: [CommonModule, FormsModule, RouterLink, ...MATERIAL_IMPORTS],
  template: `
    <div class="page-header">
      <h1>Mon panier</h1>
      <button mat-button color="warn" (click)="clear()" [disabled]="!(cart()?.items?.length)">Vider</button>
    </div>
    @if (error()) { <div class="error-box">{{ error() }}</div> }

    @if (cart(); as c) {
      @if (c.items.length === 0) {
        <div class="empty">
          <h2>Votre panier est vide</h2>
          <p>Les articles que vous ajoutez apparaîtront ici.</p>
          <a mat-flat-button color="primary" routerLink="/">Voir le catalogue</a>
        </div>
      } @else {
        <div class="cart-layout">
          <mat-card>
            <mat-card-content>
              @for (line of c.items; track line.id) {
                <div class="line-item">
                  <div style="flex:1;">
                    <a [routerLink]="['/products', line.productId]"><strong>{{ line.title }}</strong></a>
                    <div class="muted">{{ money(line.unitPriceCents) }} · stock {{ line.availableStock }}</div>
                  </div>
                  <div class="row">
                    <input type="number" min="0" [max]="line.availableStock" style="width: 76px; padding: 6px;"
                           [(ngModel)]="line.quantity" [attr.aria-label]="'Quantité de ' + line.title" (change)="update(line.productId, line.quantity)" />
                    <span class="price">{{ money(line.lineTotalCents) }}</span>
                    <button mat-icon-button color="warn" (click)="remove(line.productId)" title="Retirer">
                      <mat-icon>delete</mat-icon>
                    </button>
                  </div>
                </div>
              }
            </mat-card-content>
          </mat-card>

          <aside class="summary">
            <h2>Récapitulatif</h2>
            <div class="total"><span>Total</span><strong>{{ money(c.totalCents) }}</strong></div>
            @if (terms(); as t) {
              <details class="terms">
                <summary>Conditions générales de vente (version {{ t.version }})</summary>
                <p style="white-space: pre-line">{{ t.content }}</p>
              </details>
            }
            <label class="row" style="margin: 12px 0;">
              <input type="checkbox" [(ngModel)]="termsAccepted" />
              <span>J'accepte les conditions générales de vente</span>
            </label>
            <button mat-flat-button color="primary" (click)="checkout()" [disabled]="loading() || !termsAccepted">
              {{ loading() ? 'Redirection…' : 'Payer ' + money(c.totalCents) }}
            </button>
            @if (!termsAccepted) { <p class="muted">Acceptez les conditions pour activer le paiement.</p> }
            <p class="muted">
              Vous serez redirigé vers la page de paiement hébergée par Stripe (mode test). Aucune donnée
              de carte n'est saisie ni stockée par MarketHub.
            </p>
          </aside>
        </div>
      }
    }
  `,
})
export class CartPage {
  private readonly api = inject(ApiService);
  private readonly cartService = inject(CartService);

  readonly cart = this.cartService.cart;
  readonly terms = signal<TermsInfo | null>(null);
  readonly error = signal('');
  readonly loading = signal(false);
  termsAccepted = false;

  constructor() {
    this.cartService.load();
    this.api.get<TermsInfo>('/api/terms/current', { kind: 'CGV' }).subscribe({
      next: (terms) => this.terms.set(terms),
    });
  }

  update(productId: string, quantity: number): void {
    this.error.set('');
    this.cartService.update(productId, quantity).subscribe({
      error: (err) => {
        this.error.set(apiError(err, 'Mise à jour impossible'));
        this.cartService.load();
      },
    });
  }

  remove(productId: string): void {
    this.cartService.remove(productId).subscribe({
      error: (err) => this.error.set(apiError(err, 'Suppression impossible')),
    });
  }

  clear(): void {
    this.cartService.clear().subscribe();
  }

  checkout(): void {
    if (!this.termsAccepted) {
      this.error.set('Vous devez accepter les conditions générales de vente.');
      return;
    }
    this.loading.set(true);
    this.error.set('');
    this.api.post<CreateOrderResult>('/api/orders', { termsAccepted: true }).subscribe({
      next: (result) => {
        window.location.href = result.checkoutUrl;
      },
      error: (err) => {
        this.loading.set(false);
        this.error.set(apiError(err, 'Commande impossible'));
        this.cartService.load();
      },
    });
  }

  protected readonly money = money;
}
