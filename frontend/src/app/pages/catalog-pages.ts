import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { CartService } from '../core/cart.service';
import { apiError, money, stars } from '../core/format';
import { MATERIAL_IMPORTS } from '../core/material';
import {
  Category,
  DateRange,
  PageResponse,
  Product,
  RentalItem,
  ReviewSummary,
} from '../core/models';

function isoDate(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

@Component({
  selector: 'app-products-page',
  imports: [CommonModule, FormsModule, RouterLink, ...MATERIAL_IMPORTS],
  template: `
    <div class="page-header">
      <div>
        <h1>Achetez et louez entre particuliers</h1>
        <p class="muted">{{ totalElements() }} produit(s) en vente. Besoin d’un objet quelques jours ? <a routerLink="/rental-items">Louez-le</a>.</p>
      </div>
    </div>

    <div class="filters">
      <input type="search" placeholder="Rechercher un produit..." [(ngModel)]="q" (keyup.enter)="search(0)" />
      <select [(ngModel)]="category">
        <option value="">Toutes les catégories</option>
        @for (c of categories(); track c.id) {
          <option [value]="c.slug">{{ c.name }}</option>
        }
      </select>
      <input type="number" min="0" step="0.01" placeholder="Prix min (€)" [(ngModel)]="minPrice" (keyup.enter)="search(0)" />
      <input type="number" min="0" step="0.01" placeholder="Prix max (€)" [(ngModel)]="maxPrice" (keyup.enter)="search(0)" />
      <button mat-flat-button color="primary" (click)="search(0)">Rechercher</button>
      <button mat-button (click)="reset()">Réinitialiser</button>
    </div>

    @if (error()) { <div class="error-box">{{ error() }}</div> }
    @if (message()) { <div class="success-box toast" role="status">{{ message() }} <a routerLink="/cart">Voir le panier</a></div> }

    @if (loading()) {
      <mat-spinner diameter="32"></mat-spinner>
    }

    <div class="card-grid">
      @for (p of products(); track p.id) {
        <mat-card class="entity-card">
          <div class="thumb">
            @if (p.imageUrl) {
              <img [src]="p.imageUrl" [alt]="p.title" />
            } @else {
              {{ p.categoryName || 'MarketHub' }}
            }
          </div>
          <mat-card-content>
            <h3><a [routerLink]="['/products', p.id]">{{ p.title }}</a></h3>
            <p class="muted">
              {{ p.shopName }}@if (p.categoryName) { · {{ p.categoryName }} }
            </p>
            <p class="price">{{ money(p.priceCents) }}</p>
            @if (p.stock <= 0) { <p class="stock out">Épuisé</p> }
            @else if (p.stock <= 3) { <p class="stock">Plus que {{ p.stock }} en stock</p> }
          </mat-card-content>
          <mat-card-actions align="end">
            <a mat-button [routerLink]="['/products', p.id]">Détails</a>
            <button mat-flat-button color="primary" [disabled]="p.stock <= 0" (click)="addToCart(p)">
              Ajouter au panier
            </button>
          </mat-card-actions>
        </mat-card>
      }
    </div>
    @if (!loading() && products().length === 0) {
      <div class="empty">
        <h2>Aucun produit ne correspond</h2>
        <p>Essayez un autre mot ou élargissez la fourchette de prix.</p>
        <button mat-stroked-button (click)="reset()">Effacer les filtres</button>
      </div>
    }

    @if (totalPages() > 1) {
      <div class="pagination">
        <button mat-button [disabled]="page() === 0" (click)="search(page() - 1)">‹ Précédent</button>
        <span>Page {{ page() + 1 }} / {{ totalPages() }}</span>
        <button mat-button [disabled]="page() + 1 >= totalPages()" (click)="search(page() + 1)">Suivant ›</button>
      </div>
    }
  `,
})
export class ProductsPage {
  private readonly api = inject(ApiService);
  private readonly cart = inject(CartService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly products = signal<Product[]>([]);
  readonly categories = signal<Category[]>([]);
  readonly totalPages = signal(0);
  readonly totalElements = signal(0);
  readonly page = signal(0);
  readonly loading = signal(false);
  readonly error = signal('');
  readonly message = signal('');

  q = '';
  category = '';
  minPrice: number | null = null;
  maxPrice: number | null = null;

  constructor() {
    this.api.get<Category[]>('/api/categories').subscribe((categories) => this.categories.set(categories));
    this.search(0);
  }

  search(page: number): void {
    this.loading.set(true);
    this.error.set('');
    const min = this.minPrice != null ? Math.round(this.minPrice * 100) : null;
    const max = this.maxPrice != null ? Math.round(this.maxPrice * 100) : null;
    this.api
      .get<PageResponse<Product>>('/api/products', {
        q: this.q,
        category: this.category,
        minPrice: min,
        maxPrice: max,
        page,
      })
      .subscribe({
        next: (result) => {
          this.products.set(result.content);
          this.page.set(result.page);
          this.totalPages.set(result.totalPages);
          this.totalElements.set(result.totalElements);
          this.loading.set(false);
        },
        error: (err) => {
          this.loading.set(false);
          this.error.set(apiError(err, 'Impossible de charger le catalogue'));
        },
      });
  }

  reset(): void {
    this.q = '';
    this.category = '';
    this.minPrice = null;
    this.maxPrice = null;
    this.search(0);
  }

  addToCart(product: Product): void {
    if (!this.auth.isLoggedIn()) {
      this.router.navigate(['/login']);
      return;
    }
    this.error.set('');
    this.cart.add(product.id, 1).subscribe({
      next: () => this.message.set(`« ${product.title} » ajouté au panier`),
      error: (err) => this.error.set(apiError(err, 'Ajout impossible')),
    });
  }

  protected readonly money = money;
}

@Component({
  selector: 'app-product-detail-page',
  imports: [CommonModule, RouterLink, ...MATERIAL_IMPORTS],
  template: `
    <p><a routerLink="/">← Retour au catalogue</a></p>
    @if (error()) { <div class="error-box">{{ error() }}</div> }
    @if (product(); as p) {
      <div class="page-header"><h1>{{ p.title }}</h1></div>
      @if (message()) { <div class="success-box">{{ message() }}</div> }
      <mat-card>
        <mat-card-content>
          <div class="row">
            <div class="thumb" style="width: 280px; height: 200px; border-radius: 10px; overflow: hidden;">
              @if (p.imageUrl) {
                <img [src]="p.imageUrl" [alt]="p.title" style="width:100%;height:100%;object-fit:cover" />
              } @else {
                {{ p.categoryName || 'MarketHub' }}
              }
            </div>
            <div style="flex:1; min-width: 240px;">
              <p class="price">{{ money(p.priceCents) }}</p>
              <p class="muted">Boutique : {{ p.shopName }} · Catégorie : {{ p.categoryName || '-' }}</p>
              <p>{{ p.description }}</p>
              <p>Stock disponible : {{ p.stock }}</p>
              <button mat-flat-button color="primary" [disabled]="p.stock <= 0" (click)="addToCart()">
                Ajouter au panier
              </button>
            </div>
          </div>
        </mat-card-content>
      </mat-card>

      <div class="section" style="margin-top: 24px;">
        <h2>Avis</h2>
        @if (reviews(); as summary) {
          <p>
            Note moyenne : <strong>{{ summary.average }} / 5</strong>
            · moyenne bayésienne : {{ summary.bayesianAverage }} · {{ summary.count }} avis
          </p>
          @for (r of summary.reviews; track r.id) {
            <div class="line-item">
              <div>
                <span class="check-ok">{{ stars(r.rating) }}</span>
                <span class="muted"> {{ r.createdAt | date: 'dd/MM/yyyy' }}</span>
                @if (r.comment) { <p style="margin: 4px 0">{{ r.comment }}</p> }
              </div>
            </div>
          }
          @if (summary.count === 0) { <p class="muted">Aucun avis pour le moment.</p> }
        }
      </div>
    }
  `,
})
export class ProductDetailPage {
  private readonly api = inject(ApiService);
  private readonly cart = inject(CartService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  readonly product = signal<Product | null>(null);
  readonly reviews = signal<ReviewSummary | null>(null);
  readonly error = signal('');
  readonly message = signal('');
  private readonly id = this.route.snapshot.paramMap.get('id')!;

  constructor() {
    this.api.get<Product>('/api/products/' + this.id).subscribe({
      next: (product) => this.product.set(product),
      error: (err) => this.error.set(apiError(err, 'Produit introuvable')),
    });
    this.api.get<ReviewSummary>('/api/products/' + this.id + '/reviews').subscribe({
      next: (summary) => this.reviews.set(summary),
    });
  }

  addToCart(): void {
    if (!this.auth.isLoggedIn()) {
      this.router.navigate(['/login']);
      return;
    }
    const p = this.product();
    if (!p) {
      return;
    }
    this.cart.add(p.id, 1).subscribe({
      next: () => this.message.set('Produit ajouté au panier'),
      error: (err) => this.error.set(apiError(err, 'Ajout impossible')),
    });
  }

  protected readonly money = money;
  protected readonly stars = stars;
}

@Component({
  selector: 'app-rental-items-page',
  imports: [CommonModule, FormsModule, RouterLink, ...MATERIAL_IMPORTS],
  template: `
    <div class="page-header">
      <h1>Objets à louer</h1>
      <span class="muted">{{ totalElements() }} objet(s)</span>
    </div>
    <div class="filters">
      <input type="search" placeholder="Rechercher un objet..." [(ngModel)]="q" (keyup.enter)="search(0)" />
      <select [(ngModel)]="category">
        <option value="">Toutes les catégories</option>
        @for (c of categories(); track c.id) {
          <option [value]="c.slug">{{ c.name }}</option>
        }
      </select>
      <button mat-flat-button color="primary" (click)="search(0)">Rechercher</button>
      <button mat-button (click)="reset()">Réinitialiser</button>
    </div>
    @if (error()) { <div class="error-box">{{ error() }}</div> }
    <div class="card-grid">
      @for (item of items(); track item.id) {
        <mat-card class="entity-card">
          <div class="thumb">
            @if (item.imageUrl) {
              <img [src]="item.imageUrl" [alt]="item.title" />
            } @else {
              {{ item.categoryName || 'Location' }}
            }
          </div>
          <mat-card-content>
            <h3><a [routerLink]="['/rental-items', item.id]">{{ item.title }}</a></h3>
            <p class="muted">{{ item.categoryName || '-' }}</p>
            <p class="price">{{ money(item.dailyPriceCents) }} / jour</p>
            <p class="muted">Caution : {{ money(item.depositCents) }}</p>
          </mat-card-content>
          <mat-card-actions align="end">
            <a mat-flat-button color="primary" [routerLink]="['/rental-items', item.id]">Réserver</a>
          </mat-card-actions>
        </mat-card>
      }
    </div>
    @if (items().length === 0) { <p class="muted">Aucun objet disponible.</p> }
    @if (totalPages() > 1) {
      <div class="pagination">
        <button mat-button [disabled]="page() === 0" (click)="search(page() - 1)">‹ Précédent</button>
        <span>Page {{ page() + 1 }} / {{ totalPages() }}</span>
        <button mat-button [disabled]="page() + 1 >= totalPages()" (click)="search(page() + 1)">Suivant ›</button>
      </div>
    }
  `,
})
export class RentalItemsPage {
  private readonly api = inject(ApiService);

  readonly items = signal<RentalItem[]>([]);
  readonly categories = signal<Category[]>([]);
  readonly page = signal(0);
  readonly totalPages = signal(0);
  readonly totalElements = signal(0);
  readonly error = signal('');
  q = '';
  category = '';

  constructor() {
    this.api.get<Category[]>('/api/categories').subscribe((categories) => this.categories.set(categories));
    this.search(0);
  }

  search(page: number): void {
    this.api
      .get<PageResponse<RentalItem>>('/api/rental-items', { q: this.q, category: this.category, page })
      .subscribe({
        next: (result) => {
          this.items.set(result.content);
          this.page.set(result.page);
          this.totalPages.set(result.totalPages);
          this.totalElements.set(result.totalElements);
        },
        error: (err) => this.error.set(apiError(err, 'Impossible de charger les locations')),
      });
  }

  reset(): void {
    this.q = '';
    this.category = '';
    this.search(0);
  }

  protected readonly money = money;
}

@Component({
  selector: 'app-rental-item-detail-page',
  imports: [CommonModule, FormsModule, RouterLink, ...MATERIAL_IMPORTS],
  template: `
    <p><a routerLink="/rental-items">← Retour aux locations</a></p>
    @if (error()) { <div class="error-box">{{ error() }}</div> }
    @if (item(); as i) {
      <div class="page-header"><h1>{{ i.title }}</h1></div>
      <mat-card>
        <mat-card-content>
          <div class="row">
            <div class="thumb" style="width: 280px; height: 200px; border-radius: 10px; overflow: hidden;">
              @if (i.imageUrl) {
                <img [src]="i.imageUrl" [alt]="i.title" style="width:100%;height:100%;object-fit:cover" />
              } @else {
                {{ i.categoryName || 'Location' }}
              }
            </div>
            <div style="flex:1; min-width: 240px;">
              <p class="price">{{ money(i.dailyPriceCents) }} / jour</p>
              <p class="muted">Caution : {{ money(i.depositCents) }} · Catégorie : {{ i.categoryName || '-' }}</p>
              <p>{{ i.description }}</p>
              <p class="muted">Location limitée à 7 jours dans le MVP.</p>
            </div>
          </div>
          <mat-divider style="margin: 18px 0"></mat-divider>
          <h3>Réserver</h3>
          <div class="form-grid">
            <label>Date de début<input type="date" [(ngModel)]="startDate" /></label>
            <label>Date de fin<input type="date" [(ngModel)]="endDate" /></label>
            <div class="row" style="align-items: end;">
              <button mat-stroked-button (click)="checkAvailability()">Vérifier les disponibilités</button>
            </div>
          </div>
          @if (busy().length > 0) {
            <div class="info-box">
              Périodes déjà réservées :
              @for (range of busy(); track range.startDate + range.endDate) {
                <span class="status-chip warn">{{ range.startDate }} → {{ range.endDate }}</span>
              }
            </div>
          } @else if (checkedAvailability()) {
            <div class="success-box">Ces dates sont disponibles.</div>
          }
          <div class="row" style="margin-top: 12px;">
            <button mat-flat-button color="primary" (click)="createRental()" [disabled]="booking()">
              Réserver et payer le loyer
            </button>
          </div>
          @if (message()) { <div class="success-box">{{ message() }}</div> }
        </mat-card-content>
      </mat-card>

      <div class="section" style="margin-top: 24px;">
        <h2>Avis sur cet objet</h2>
        @if (reviews(); as summary) {
          <p>
            Note moyenne : <strong>{{ summary.average }} / 5</strong>
            · moyenne bayésienne : {{ summary.bayesianAverage }} · {{ summary.count }} avis
          </p>
          @for (r of summary.reviews; track r.id) {
            <div class="line-item">
              <div>
                <span class="check-ok">{{ stars(r.rating) }}</span>
                @if (r.comment) { <p style="margin: 4px 0">{{ r.comment }}</p> }
              </div>
            </div>
          }
          @if (summary.count === 0) { <p class="muted">Aucun avis pour le moment.</p> }
        }
      </div>
    }
  `,
})
export class RentalItemDetailPage {
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  readonly item = signal<RentalItem | null>(null);
  readonly busy = signal<DateRange[]>([]);
  readonly reviews = signal<ReviewSummary | null>(null);
  readonly error = signal('');
  readonly message = signal('');
  readonly booking = signal(false);
  readonly checkedAvailability = signal(false);
  startDate = '';
  endDate = '';
  private readonly id = this.route.snapshot.paramMap.get('id')!;

  constructor() {
    const start = new Date();
    start.setDate(start.getDate() + 1);
    const end = new Date(start);
    end.setDate(end.getDate() + 1);
    this.startDate = isoDate(start);
    this.endDate = isoDate(end);

    this.api.get<RentalItem>('/api/rental-items/' + this.id).subscribe({
      next: (item) => this.item.set(item),
      error: (err) => this.error.set(apiError(err, 'Objet introuvable')),
    });
    this.api.get<ReviewSummary>('/api/rental-items/' + this.id + '/reviews').subscribe({
      next: (summary) => this.reviews.set(summary),
    });
  }

  checkAvailability(): void {
    this.error.set('');
    this.api
      .get<DateRange[]>('/api/rental-items/' + this.id + '/availability', {
        from: this.startDate,
        to: this.endDate,
      })
      .subscribe({
        next: (ranges) => {
          this.busy.set(ranges);
          this.checkedAvailability.set(true);
        },
        error: (err) => this.error.set(apiError(err, 'Vérification impossible')),
      });
  }

  createRental(): void {
    if (!this.auth.isLoggedIn()) {
      this.router.navigate(['/login']);
      return;
    }
    this.booking.set(true);
    this.error.set('');
    this.api
      .post<{ rentalId: string; rentCheckoutUrl: string }>('/api/rentals', {
        itemId: this.id,
        startDate: this.startDate,
        endDate: this.endDate,
      })
      .subscribe({
        next: (result) => {
          window.location.href = result.rentCheckoutUrl;
        },
        error: (err) => {
          this.booking.set(false);
          this.error.set(apiError(err, 'Réservation impossible'));
        },
      });
  }

  protected readonly money = money;
  protected readonly stars = stars;
}
