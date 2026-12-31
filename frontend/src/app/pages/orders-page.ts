import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { apiError, money, statusClass } from '../core/format';
import { MATERIAL_IMPORTS } from '../core/material';
import { OrderView } from '../core/models';

@Component({
  selector: 'app-orders-page',
  imports: [CommonModule, FormsModule, RouterLink, ...MATERIAL_IMPORTS],
  template: `
    <div class="page-header"><h1>Mes commandes</h1></div>
    @if (error()) { <div class="error-box">{{ error() }}</div> }
    @if (message()) { <div class="success-box">{{ message() }}</div> }
    @if (orders().length === 0) {
      <mat-card><mat-card-content><p>Aucune commande pour le moment.</p>
        <a mat-flat-button color="primary" routerLink="/">Voir le catalogue</a>
      </mat-card-content></mat-card>
    }
    @for (order of orders(); track order.id) {
      <mat-card style="margin-bottom: 18px;">
        <mat-card-content>
          <div class="row">
            <strong>Commande {{ order.id.slice(0, 8) }}</strong>
            <span class="status-chip" [class]="'status-chip ' + statusClass(order.status)">{{ order.status }}</span>
            <span class="spacer"></span>
            <span class="price">{{ money(order.totalCents) }}</span>
          </div>
          <p class="muted">
            Passée le {{ order.createdAt | date: 'dd/MM/yyyy HH:mm' }} · CGV acceptées le
            {{ order.termsAcceptedAt | date: 'dd/MM/yyyy HH:mm' }}
          </p>
          @for (line of order.lines; track line.id) {
            <div class="line-item">
              <span>{{ line.quantity }} × {{ line.title }}</span>
              <span>{{ money(line.lineTotalCents) }}</span>
            </div>
          }
          <div class="row" style="margin-top: 12px;">
            @if (order.status === 'PENDING_PAYMENT') {
              <button mat-stroked-button color="warn" (click)="cancel(order.id)">Annuler la commande</button>
              <span class="muted">Le stock est réservé 30 minutes en attendant le paiement.</span>
            }
            @if (order.status === 'PAID') {
              <span class="muted">Paiement confirmé. Le vendeur prépare l'expédition.</span>
            }
            @if (order.status === 'SHIPPED') {
              <button mat-flat-button color="primary" (click)="confirmReceipt(order.id)">Confirmer la réception</button>
            }
            @if (order.status === 'DELIVERED') {
              <button mat-flat-button color="primary" (click)="confirmReceipt(order.id)">Finaliser la commande</button>
            }
          </div>
          @if (order.status === 'COMPLETED') {
            <mat-divider style="margin: 14px 0"></mat-divider>
            <div class="form-grid">
              <label>Votre note
                <select #rating>
                  <option value="5">5 — Excellent</option>
                  <option value="4">4 — Très bien</option>
                  <option value="3">3 — Correct</option>
                  <option value="2">2 — Moyen</option>
                  <option value="1">1 — Mauvais</option>
                </select>
              </label>
              <label style="grid-column: span 2;">Commentaire
                <textarea #comment rows="2" placeholder="Votre avis sur cette commande"></textarea>
              </label>
              <button mat-flat-button color="primary" (click)="submitReview(order.id, rating.value, comment.value)">
                Publier l'avis
              </button>
            </div>
          }
        </mat-card-content>
      </mat-card>
    }
  `,
})
export class OrdersPage {
  private readonly api = inject(ApiService);

  readonly orders = signal<OrderView[]>([]);
  readonly error = signal('');
  readonly message = signal('');

  constructor() {
    this.load();
  }

  load(): void {
    this.api.get<OrderView[]>('/api/orders').subscribe({
      next: (orders) => this.orders.set(orders),
      error: (err) => this.error.set(apiError(err, 'Impossible de charger les commandes')),
    });
  }

  cancel(orderId: string): void {
    this.error.set('');
    this.api.post<OrderView>('/api/orders/' + orderId + '/cancel').subscribe({
      next: () => {
        this.message.set('Commande annulée');
        this.load();
      },
      error: (err) => this.error.set(apiError(err, 'Annulation impossible')),
    });
  }

  confirmReceipt(orderId: string): void {
    this.error.set('');
    this.api.post<OrderView>('/api/orders/' + orderId + '/confirm-receipt').subscribe({
      next: () => {
        this.message.set('Réception confirmée, vous pouvez laisser un avis.');
        this.load();
      },
      error: (err) => this.error.set(apiError(err, 'Confirmation impossible')),
    });
  }

  submitReview(orderId: string, rating: string, comment: string): void {
    this.error.set('');
    this.api
      .post('/api/reviews', {
        kind: 'ORDER',
        referenceId: orderId,
        rating: Number(rating),
        comment,
      })
      .subscribe({
        next: () => this.message.set('Avis publié'),
        error: (err) => this.error.set(apiError(err, 'Publication impossible')),
      });
  }

  protected readonly money = money;
  protected readonly statusClass = statusClass;
}

