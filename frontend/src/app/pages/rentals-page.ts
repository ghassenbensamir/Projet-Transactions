import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { apiError, money, statusClass } from '../core/format';
import { MATERIAL_IMPORTS } from '../core/material';
import { RentalView } from '../core/models';

@Component({
  selector: 'app-rentals-page',
  imports: [CommonModule, FormsModule, RouterLink, ...MATERIAL_IMPORTS],
  template: `
    <div class="page-header">
      <h1>Mes locations</h1>
      <a mat-stroked-button routerLink="/rental-items">Louer un objet</a>
    </div>
    @if (error()) { <div class="error-box">{{ error() }}</div> }
    @if (message()) { <div class="success-box">{{ message() }}</div> }
    @if (rentals().length === 0) {
      <mat-card><mat-card-content><p>Aucune location pour le moment.</p>
        <a mat-flat-button color="primary" routerLink="/rental-items">Voir les objets</a>
      </mat-card-content></mat-card>
    }
    @for (rental of rentals(); track rental.id) {
      <mat-card style="margin-bottom: 18px;">
        <mat-card-content>
          <div class="row">
            <strong><a [routerLink]="['/rental-items', rental.itemId]">{{ rental.itemTitle }}</a></strong>
            <span class="status-chip" [class]="'status-chip ' + statusClass(rental.status)">{{ rental.status }}</span>
            <span class="status-chip" [class]="'status-chip ' + statusClass(rental.depositStatus)">
              Caution : {{ rental.depositStatus }}
            </span>
            <span class="spacer"></span>
            <span class="muted">du {{ rental.startDate }} au {{ rental.endDate }}</span>
          </div>
          <p class="muted">
            Loyer {{ money(rental.rentCents) }} · frais de service {{ money(rental.platformFeeCents) }}
            · commission loueur {{ money(rental.commissionCents) }} · caution {{ money(rental.depositCents) }}
          </p>
          <div class="row">
            @if (depositPayable(rental)) {
              <button mat-flat-button color="primary" (click)="payDeposit(rental.id)">
                Payer la caution (pré-autorisation)
              </button>
            }
            @if (rental.status === 'PENDING_PAYMENT' || rental.status === 'CONFIRMED') {
              <button mat-stroked-button color="warn" (click)="cancel(rental.id)">Annuler</button>
            }
            @if (rental.contractId) {
              <a mat-stroked-button [routerLink]="['/contracts', rental.contractId]">Voir le contrat</a>
            }
            @if (rental.status === 'CONFIRMED') {
              <span class="muted">En attente de la remise de l'objet par le loueur.</span>
            }
            @if (rental.status === 'ACTIVE') {
              <span class="muted">Objet en location — retour à effectuer par le loueur.</span>
            }
            @if (rental.status === 'DISPUTED') {
              <span class="muted">Litige en cours d'examen par l'administration.</span>
            }
          </div>
          @if (rental.status === 'COMPLETED') {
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
                <textarea #comment rows="2" placeholder="Votre avis sur la location"></textarea>
              </label>
              <button mat-flat-button color="primary" (click)="submitReview(rental.id, rating.value, comment.value)">
                Publier l'avis
              </button>
            </div>
          }
        </mat-card-content>
      </mat-card>
    }
  `,
})
export class RentalsPage {
  private readonly api = inject(ApiService);
  readonly rentals = signal<RentalView[]>([]);
  readonly error = signal('');
  readonly message = signal('');

  constructor() {
    this.load();
  }

  load(): void {
    this.api.get<RentalView[]>('/api/rentals').subscribe({
      next: (rentals) => this.rentals.set(rentals),
      error: (err) => this.error.set(apiError(err, 'Impossible de charger les locations')),
    });
  }

  depositPayable(rental: RentalView): boolean {
    return (
      rental.depositCents > 0 &&
      ['PENDING', 'FAILED', 'CANCELLED'].includes(rental.depositStatus) &&
      ['PENDING_PAYMENT', 'CONFIRMED'].includes(rental.status)
    );
  }

  payDeposit(rentalId: string): void {
    this.error.set('');
    this.api.post<{ checkoutUrl: string }>('/api/rentals/' + rentalId + '/deposit-checkout').subscribe({
      next: (result) => (window.location.href = result.checkoutUrl),
      error: (err) => this.error.set(apiError(err, 'Paiement de la caution impossible')),
    });
  }

  cancel(rentalId: string): void {
    this.error.set('');
    this.api.post<RentalView>('/api/rentals/' + rentalId + '/cancel').subscribe({
      next: () => {
        this.message.set('Location annulée');
        this.load();
      },
      error: (err) => this.error.set(apiError(err, 'Annulation impossible')),
    });
  }

  submitReview(rentalId: string, rating: string, comment: string): void {
    this.error.set('');
    this.api
      .post('/api/reviews', { kind: 'RENTAL', referenceId: rentalId, rating: Number(rating), comment })
      .subscribe({
        next: () => this.message.set('Avis publié'),
        error: (err) => this.error.set(apiError(err, 'Publication impossible')),
      });
  }

  protected readonly money = money;
  protected readonly statusClass = statusClass;
}

