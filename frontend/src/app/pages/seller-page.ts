import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../core/api.service';
import { apiError, centsFromEuros, money, statusClass } from '../core/format';
import { MATERIAL_IMPORTS } from '../core/material';
import { Category, OrderView, Product, Shop } from '../core/models';

@Component({
  selector: 'app-seller-page',
  imports: [CommonModule, FormsModule, ...MATERIAL_IMPORTS],
  template: `
    <div class="page-header"><h1>Espace vendeur</h1></div>
    @if (error()) { <div class="error-box">{{ error() }}</div> }
    @if (message()) { <div class="success-box">{{ message() }}</div> }

    <div class="section">
      <h2>Mes boutiques</h2>
      <mat-card>
        <mat-card-content>
          <div class="form-grid">
            <label>Nom de la boutique<input type="text" [(ngModel)]="shopName" /></label>
            <label>Description<input type="text" [(ngModel)]="shopDescription" /></label>
            <button mat-flat-button color="primary" (click)="createShop()">Créer la boutique</button>
          </div>
          <mat-divider style="margin: 14px 0"></mat-divider>
          @for (shop of shops(); track shop.id) {
            <div class="line-item">
              <span><strong>{{ shop.name }}</strong> — {{ shop.description }}</span>
              <span class="muted">{{ shop.id.slice(0, 8) }} · {{ shop.status }}</span>
            </div>
          }
          @if (shops().length === 0) { <p class="muted">Aucune boutique : créez-en une pour vendre.</p> }
        </mat-card-content>
      </mat-card>
    </div>

    <div class="section">
      <h2>{{ editingProductId() ? 'Modifier le produit' : 'Ajouter un produit' }}</h2>
      <mat-card>
        <mat-card-content>
          <div class="form-grid">
            <label>Boutique
              <select [(ngModel)]="productShopId">
                <option value="">(boutique principale)</option>
                @for (shop of shops(); track shop.id) {
                  <option [value]="shop.id">{{ shop.name }}</option>
                }
              </select>
            </label>
            <label>Catégorie
              <select [(ngModel)]="productCategoryId">
                <option value="">(sans catégorie)</option>
                @for (category of categories(); track category.id) {
                  <option [value]="category.id">{{ category.name }}</option>
                }
              </select>
            </label>
            <label>Titre<input type="text" [(ngModel)]="productTitle" /></label>
            <label>Prix (€)<input type="number" min="0" step="0.01" [(ngModel)]="productPrice" /></label>
            <label>Stock<input type="number" min="0" step="1" [(ngModel)]="productStock" /></label>
            <label style="grid-column: span 2;">Description<input type="text" [(ngModel)]="productDescription" /></label>
          </div>
          <div class="row" style="margin-top: 12px;">
            <button mat-flat-button color="primary" (click)="saveProduct()">
              {{ editingProductId() ? 'Enregistrer' : 'Ajouter le produit' }}
            </button>
            @if (editingProductId()) {
              <button mat-button (click)="cancelEdit()">Annuler</button>
            }
          </div>
        </mat-card-content>
      </mat-card>
      <table class="simple" style="margin-top: 14px;">
        <thead><tr><th>Titre</th><th>Prix</th><th>Stock</th><th>Boutique</th><th></th></tr></thead>
        <tbody>
          @for (p of products(); track p.id) {
            <tr>
              <td>{{ p.title }}</td>
              <td>{{ money(p.priceCents) }}</td>
              <td>{{ p.stock }}</td>
              <td>{{ p.shopName }}</td>
              <td class="row">
                <button mat-button (click)="editProduct(p)">Modifier</button>
                <button mat-button color="warn" (click)="deleteProduct(p)">Supprimer</button>
              </td>
            </tr>
          }
          @if (products().length === 0) {
            <tr><td colspan="5" class="muted">Aucun produit.</td></tr>
          }
        </tbody>
      </table>
    </div>

    <div class="section">
      <h2>Commandes reçues</h2>
      @if (orders().length === 0) { <p class="muted">Aucune commande.</p> }
      @for (order of orders(); track order.id) {
        <mat-card style="margin-bottom: 12px;">
          <mat-card-content>
            <div class="row">
              <strong>Commande {{ order.id.slice(0, 8) }}</strong>
              <span class="status-chip" [class]="'status-chip ' + statusClass(order.status)">{{ order.status }}</span>
              <span class="spacer"></span>
              <span class="price">{{ money(order.totalCents) }}</span>
            </div>
            @for (line of order.lines; track line.id) {
              <div class="line-item">
                <span>{{ line.quantity }} × {{ line.title }}</span>
                <span>{{ money(line.lineTotalCents) }} (commission {{ money(line.commissionCents) }})</span>
              </div>
            }
            @if (order.status === 'PAID') {
              <button mat-flat-button color="primary" style="margin-top: 10px;" (click)="ship(order.id)">
                Marquer comme expédiée
              </button>
            }
          </mat-card-content>
        </mat-card>
      }
    </div>
  `,
})
export class SellerPage {
  private readonly api = inject(ApiService);

  readonly shops = signal<Shop[]>([]);
  readonly products = signal<Product[]>([]);
  readonly orders = signal<OrderView[]>([]);
  readonly categories = signal<Category[]>([]);
  readonly error = signal('');
  readonly message = signal('');
  readonly editingProductId = signal<string | null>(null);

  shopName = '';
  shopDescription = '';
  productShopId = '';
  productCategoryId = '';
  productTitle = '';
  productDescription = '';
  productPrice: number | null = null;
  productStock: number | null = null;

  constructor() {
    this.api.get<Category[]>('/api/categories').subscribe((categories) => this.categories.set(categories));
    this.reload();
  }

  reload(): void {
    this.api.get<Shop[]>('/api/seller/shops').subscribe({
      next: (shops) => this.shops.set(shops),
      error: (err) => this.error.set(apiError(err)),
    });
    this.api.get<Product[]>('/api/seller/products').subscribe({
      next: (products) => this.products.set(products),
      error: (err) => this.error.set(apiError(err)),
    });
    this.api.get<OrderView[]>('/api/seller/orders').subscribe({
      next: (orders) => this.orders.set(orders),
      error: (err) => this.error.set(apiError(err)),
    });
  }

  createShop(): void {
    this.error.set('');
    this.api.post<Shop>('/api/seller/shops', { name: this.shopName, description: this.shopDescription }).subscribe({
      next: () => {
        this.message.set('Boutique créée');
        this.shopName = '';
        this.shopDescription = '';
        this.reload();
      },
      error: (err) => this.error.set(apiError(err, 'Création impossible')),
    });
  }

  saveProduct(): void {
    this.error.set('');
    const priceCents = centsFromEuros(this.productPrice);
    const stock = this.productStock == null ? null : Number(this.productStock);
    if (priceCents == null || stock == null || !this.productTitle.trim()) {
      this.error.set('Titre, prix et stock sont requis.');
      return;
    }
    const body = {
      shopId: this.productShopId || null,
      categoryId: this.productCategoryId || null,
      title: this.productTitle.trim(),
      description: this.productDescription,
      priceCents,
      stock,
      imageUrl: null,
    };
    const editing = this.editingProductId();
    const request = editing
      ? this.api.put<Product>('/api/seller/products/' + editing, body)
      : this.api.post<Product>('/api/seller/products', body);
    request.subscribe({
      next: () => {
        this.message.set(editing ? 'Produit modifié' : 'Produit ajouté');
        this.cancelEdit();
        this.reload();
      },
      error: (err) => this.error.set(apiError(err, 'Enregistrement impossible')),
    });
  }

  editProduct(product: Product): void {
    this.editingProductId.set(product.id);
    this.productShopId = product.shopId;
    this.productCategoryId = product.categoryId ?? '';
    this.productTitle = product.title;
    this.productDescription = product.description ?? '';
    this.productPrice = product.priceCents / 100;
    this.productStock = product.stock;
  }

  cancelEdit(): void {
    this.editingProductId.set(null);
    this.productShopId = '';
    this.productCategoryId = '';
    this.productTitle = '';
    this.productDescription = '';
    this.productPrice = null;
    this.productStock = null;
  }

  deleteProduct(product: Product): void {
    this.error.set('');
    this.api.delete('/api/seller/products/' + product.id).subscribe({
      next: () => {
        this.message.set('Produit supprimé');
        this.reload();
      },
      error: (err) => this.error.set(apiError(err, 'Suppression impossible (produit peut-être commandé)')),
    });
  }

  ship(orderId: string): void {
    this.error.set('');
    this.api.patch<OrderView>('/api/seller/orders/' + orderId + '/ship').subscribe({
      next: () => {
        this.message.set('Commande marquée comme expédiée');
        this.reload();
      },
      error: (err) => this.error.set(apiError(err, 'Expédition impossible')),
    });
  }

  protected readonly money = money;
  protected readonly statusClass = statusClass;
}

