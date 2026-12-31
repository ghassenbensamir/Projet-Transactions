import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { apiError, centsFromEuros, money, statusClass } from '../core/format';
import { MATERIAL_IMPORTS } from '../core/material';
import { Category, RentalItem, RentalView } from '../core/models';

@Component({
  selector: 'app-lender-page',
  imports: [CommonModule, FormsModule, RouterLink, ...MATERIAL_IMPORTS],
  template: `
    <div class="page-header"><h1>Espace loueur</h1></div>
    @if (error()) { <div class="error-box">{{ error() }}</div> }
    @if (message()) { <div class="success-box">{{ message() }}</div> }

    <div class="section">
      <h2>{{ editingItemId() ? 'Modifier l\\'objet' : 'Ajouter un objet à louer' }}</h2>
      <mat-card>
        <mat-card-content>
          <div class="form-grid">
            <label>Catégorie
              <select [(ngModel)]="itemCategoryId">
                <option value="">(sans catégorie)</option>
                @for (category of categories(); track category.id) {
                  <option [value]="category.id">{{ category.name }}</option>
                }
              </select>
            </label>
            <label>Titre<input type="text" [(ngModel)]="itemTitle" /></label>
            <label>Prix par jour (€)<input type="number" min="0" step="0.01" [(ngModel)]="itemDaily" /></label>
            <label>Caution (€)<input type="number" min="0" step="0.01" [(ngModel)]="itemDeposit" /></label>
            <label style="grid-column: span 2;">Description<input type="text" [(ngModel)]="itemDescription" /></label>
          </div>
          <div class="row" style="margin-top: 12px;">
            <button mat-flat-button color="primary" (click)="saveItem()">
              {{ editingItemId() ? 'Enregistrer' : 'Ajouter l\\'objet' }}
            </button>
            @if (editingItemId()) {
              <button mat-button (click)="cancelEdit()">Annuler</button>
            }
          </div>
        </mat-card-content>
      </mat-card>
      <table class="simple" style="margin-top: 14px;">
        <thead><tr><th>Titre</th><th>Prix / jour</th><th>Caution</th><th>Statut</th><th></th></tr></thead>
        <tbody>
          @for (item of items(); track item.id) {
            <tr>
              <td>{{ item.title }}</td>
              <td>{{ money(item.dailyPriceCents) }}</td>
              <td>{{ money(item.depositCents) }}</td>
              <td><span class="status-chip" [class]="'status-chip ' + statusClass(item.status)">{{ item.status }}</span></td>
              <td class="row">
                <button mat-button (click)="editItem(item)">Modifier</button>
                <button mat-button (click)="toggleStatus(item)">
                  {{ item.status === 'ACTIVE' ? 'Désactiver' : 'Activer' }}
                </button>
              </td>
            </tr>
          }
          @if (items().length === 0) {
            <tr><td colspan="5" class="muted">Aucun objet.</td></tr>
          }
        </tbody>
      </table>
    </div>

    <div class="section">
      <h2>Locations de mes objets</h2>
      @if (rentals().length === 0) { <p class="muted">Aucune location.</p> }
      @for (rental of rentals(); track rental.id) {
        <mat-card style="margin-bottom: 12px;">
          <mat-card-content>
            <div class="row">
              <strong>{{ rental.itemTitle }}</strong>
              <span class="status-chip" [class]="'status-chip ' + statusClass(rental.status)">{{ rental.status }}</span>
              <span class="status-chip" [class]="'status-chip ' + statusClass(rental.depositStatus)">
                Caution : {{ rental.depositStatus }}
              </span>
              <span class="spacer"></span>
              <span class="muted">du {{ rental.startDate }} au {{ rental.endDate }}</span>
            </div>
            <p class="muted">
              Locataire : {{ rental.renterId.slice(0, 8) }} · loyer {{ money(rental.rentCents) }}
              · votre part {{ money(rental.rentCents - rental.commissionCents) }}
            </p>
            <div class="row">
              @if (rental.status === 'CONFIRMED') {
                <button mat-flat-button color="primary" (click)="handover(rental.id)">Remettre l'objet</button>
              }
              @if (rental.status === 'ACTIVE') {
                <input #reason type="text" placeholder="Motif du dommage (si endommagé)" style="padding: 8px; border: 1px solid #cbd5e1; border-radius: 8px;" />
                <button mat-flat-button color="primary" (click)="returnItem(rental.id, false, '')">
                  Retour sans dommage
                </button>
                <button mat-stroked-button color="warn" (click)="returnItem(rental.id, true, reason.value)">
                  Retour avec dommage
                </button>
              }
              @if (rental.contractId) {
                <a mat-stroked-button [routerLink]="['/contracts', rental.contractId]">Voir le contrat</a>
              }
            </div>
          </mat-card-content>
        </mat-card>
      }
    </div>
  `,
})
export class LenderPage {
  private readonly api = inject(ApiService);

  readonly items = signal<RentalItem[]>([]);
  readonly rentals = signal<RentalView[]>([]);
  readonly categories = signal<Category[]>([]);
  readonly error = signal('');
  readonly message = signal('');
  readonly editingItemId = signal<string | null>(null);
  editingItemStatus = 'ACTIVE';

  itemCategoryId = '';
  itemTitle = '';
  itemDescription = '';
  itemDaily: number | null = null;
  itemDeposit: number | null = null;

  constructor() {
    this.api.get<Category[]>('/api/categories').subscribe((categories) => this.categories.set(categories));
    this.reload();
  }

  reload(): void {
    this.api.get<RentalItem[]>('/api/lender/items').subscribe({
      next: (items) => this.items.set(items),
      error: (err) => this.error.set(apiError(err)),
    });
    this.api.get<RentalView[]>('/api/lender/rentals').subscribe({
      next: (rentals) => this.rentals.set(rentals),
      error: (err) => this.error.set(apiError(err)),
    });
  }

  saveItem(): void {
    this.error.set('');
    const daily = centsFromEuros(this.itemDaily);
    const deposit = centsFromEuros(this.itemDeposit) ?? 0;
    if (daily == null || !this.itemTitle.trim()) {
      this.error.set('Titre et prix par jour sont requis.');
      return;
    }
    const body = {
      categoryId: this.itemCategoryId || null,
      title: this.itemTitle.trim(),
      description: this.itemDescription,
      dailyPriceCents: daily,
      depositCents: deposit,
      imageUrl: null,
      status: this.editingItemStatus,
    };
    const editing = this.editingItemId();
    const request = editing
      ? this.api.put<RentalItem>('/api/lender/items/' + editing, body)
      : this.api.post<RentalItem>('/api/lender/items', body);
    request.subscribe({
      next: () => {
        this.message.set(editing ? 'Objet modifié' : 'Objet ajouté');
        this.cancelEdit();
        this.reload();
      },
      error: (err) => this.error.set(apiError(err, 'Enregistrement impossible')),
    });
  }

  editItem(item: RentalItem): void {
    this.editingItemId.set(item.id);
    this.editingItemStatus = item.status;
    this.itemCategoryId = item.categoryId ?? '';
    this.itemTitle = item.title;
    this.itemDescription = item.description ?? '';
    this.itemDaily = item.dailyPriceCents / 100;
    this.itemDeposit = item.depositCents / 100;
  }

  cancelEdit(): void {
    this.editingItemId.set(null);
    this.editingItemStatus = 'ACTIVE';
    this.itemCategoryId = '';
    this.itemTitle = '';
    this.itemDescription = '';
    this.itemDaily = null;
    this.itemDeposit = null;
  }

  toggleStatus(item: RentalItem): void {
    this.error.set('');
    const body = {
      categoryId: item.categoryId,
      title: item.title,
      description: item.description,
      dailyPriceCents: item.dailyPriceCents,
      depositCents: item.depositCents,
      imageUrl: item.imageUrl,
      status: item.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE',
    };
    this.api.put<RentalItem>('/api/lender/items/' + item.id, body).subscribe({
      next: () => this.reload(),
      error: (err) => this.error.set(apiError(err, 'Modification impossible')),
    });
  }

  handover(rentalId: string): void {
    this.error.set('');
    this.api.patch<RentalView>('/api/lender/rentals/' + rentalId + '/handover').subscribe({
      next: () => {
        this.message.set('Objet remis au locataire');
        this.reload();
      },
      error: (err) => this.error.set(apiError(err, 'Remise impossible')),
    });
  }

  returnItem(rentalId: string, damaged: boolean, damageDescription: string): void {
    this.error.set('');
    this.api
      .patch<RentalView>('/api/lender/rentals/' + rentalId + '/return', { damaged, damageDescription })
      .subscribe({
        next: (rental) => {
          this.message.set(
            rental.status === 'DISPUTED' ? 'Dommage signalé : litige ouvert' : 'Retour enregistré, caution libérée',
          );
          this.reload();
        },
        error: (err) => this.error.set(apiError(err, 'Retour impossible')),
      });
  }

  protected readonly money = money;
  protected readonly statusClass = statusClass;
}

