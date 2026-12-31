import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../core/api.service';
import { apiError, centsFromEuros, money, statusClass } from '../core/format';
import { MATERIAL_IMPORTS } from '../core/material';
import { DisputeInfo, User } from '../core/models';

@Component({
  selector: 'app-admin-page',
  imports: [CommonModule, FormsModule, ...MATERIAL_IMPORTS],
  template: `
    <div class="page-header"><h1>Administration</h1></div>
    @if (error()) { <div class="error-box">{{ error() }}</div> }
    @if (message()) { <div class="success-box">{{ message() }}</div> }

    <div class="section">
      <h2>Utilisateurs</h2>
      <table class="simple">
        <thead><tr><th>Nom</th><th>Email</th><th>Rôles</th><th>Statut</th><th></th></tr></thead>
        <tbody>
          @for (user of users(); track user.id) {
            <tr>
              <td>{{ user.fullName }}</td>
              <td>{{ user.email }}</td>
              <td>{{ user.roles.join(', ') }}</td>
              <td><span class="status-chip" [class]="'status-chip ' + statusClass(user.status)">{{ user.status }}</span></td>
              <td class="row">
                @if (user.status === 'PENDING') {
                  <button mat-flat-button color="primary" (click)="approve(user.id)">Approuver</button>
                }
                @if (user.status !== 'SUSPENDED') {
                  <button mat-button color="warn" (click)="setStatus(user.id, 'SUSPENDED')">Suspendre</button>
                } @else {
                  <button mat-button (click)="setStatus(user.id, 'ACTIVE')">Réactiver</button>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </div>

    <div class="section">
      <h2>Paramètres de la plateforme</h2>
      <mat-card>
        <mat-card-content>
          <div class="form-grid">
            @for (row of settingsRows(); track row.key) {
              <label>{{ row.key }}<input type="text" [(ngModel)]="row.value" /></label>
            }
          </div>
          <div class="row" style="margin-top: 12px;">
            <button mat-flat-button color="primary" (click)="saveSettings()">Enregistrer les paramètres</button>
          </div>
          <p class="muted">
            Taux de commission et frais de service (décimaux, ex. 0.10 pour 10 %), paramètres de
            moyenne bayésienne des avis.
          </p>
        </mat-card-content>
      </mat-card>
    </div>

    <div class="section">
      <h2>Litiges de location</h2>
      @if (disputes().length === 0) { <p class="muted">Aucun litige.</p> }
      @for (dispute of disputes(); track dispute.id) {
        <mat-card style="margin-bottom: 12px;">
          <mat-card-content>
            <div class="row">
              <strong>Location {{ dispute.rentalId.slice(0, 8) }}</strong>
              <span class="status-chip" [class]="'status-chip ' + statusClass(dispute.status)">{{ dispute.status }}</span>
              @if (dispute.resolution) {
                <span class="status-chip info">{{ dispute.resolution }} {{ money(dispute.captureCents) }}</span>
              }
              <span class="spacer"></span>
              <span class="muted">{{ dispute.createdAt | date: 'dd/MM/yyyy HH:mm' }}</span>
            </div>
            <p>{{ dispute.reason }}</p>
            @if (dispute.status === 'OPEN') {
              <div class="row">
                <input #capture type="number" min="0" step="0.01" placeholder="Montant à capturer (€)"
                       style="padding: 8px; border: 1px solid #cbd5e1; border-radius: 8px;" />
                <button mat-flat-button color="primary" (click)="resolveCapture(dispute.id, capture.value)">
                  Capturer la caution
                </button>
                <button mat-stroked-button (click)="resolve(dispute.id, 'RELEASE', 0)">
                  Libérer la caution
                </button>
              </div>
            }
          </mat-card-content>
        </mat-card>
      }
    </div>
  `,
})
export class AdminPage {
  private readonly api = inject(ApiService);

  readonly users = signal<User[]>([]);
  readonly disputes = signal<DisputeInfo[]>([]);
  readonly settingsRows = signal<{ key: string; value: string }[]>([]);
  readonly error = signal('');
  readonly message = signal('');

  constructor() {
    this.load();
  }

  load(): void {
    this.api.get<User[]>('/api/admin/users').subscribe({
      next: (users) => this.users.set(users),
      error: (err) => this.error.set(apiError(err)),
    });
    this.api.get<DisputeInfo[]>('/api/admin/disputes').subscribe({
      next: (disputes) => this.disputes.set(disputes),
      error: (err) => this.error.set(apiError(err)),
    });
    this.api.get<Record<string, string>>('/api/admin/settings').subscribe({
      next: (settings) =>
        this.settingsRows.set(Object.entries(settings).map(([key, value]) => ({ key, value }))),
      error: (err) => this.error.set(apiError(err)),
    });
  }

  approve(userId: string): void {
    this.error.set('');
    this.api.post('/api/admin/users/' + userId + '/approve').subscribe({
      next: () => {
        this.message.set('Compte approuvé');
        this.load();
      },
      error: (err) => this.error.set(apiError(err, 'Approbation impossible')),
    });
  }

  setStatus(userId: string, status: string): void {
    this.error.set('');
    this.api.patch('/api/admin/users/' + userId, { status }).subscribe({
      next: () => {
        this.message.set('Statut mis à jour');
        this.load();
      },
      error: (err) => this.error.set(apiError(err, 'Mise à jour impossible')),
    });
  }

  saveSettings(): void {
    this.error.set('');
    const body: Record<string, string> = {};
    for (const row of this.settingsRows()) {
      body[row.key] = row.value;
    }
    this.api.put<Record<string, string>>('/api/admin/settings', body).subscribe({
      next: (settings) => {
        this.settingsRows.set(Object.entries(settings).map(([key, value]) => ({ key, value })));
        this.message.set('Paramètres enregistrés');
      },
      error: (err) => this.error.set(apiError(err, 'Enregistrement impossible')),
    });
  }

  resolveCapture(disputeId: string, amountEuros: string): void {
    const captureCents = centsFromEuros(amountEuros);
    if (captureCents == null || captureCents <= 0) {
      this.error.set('Saisissez un montant de capture valide.');
      return;
    }
    this.resolve(disputeId, 'CAPTURE', captureCents);
  }

  resolve(disputeId: string, resolution: string, captureCents: number): void {
    this.error.set('');
    this.api
      .post('/api/admin/disputes/' + disputeId + '/resolve', { resolution, captureCents })
      .subscribe({
        next: () => {
          this.message.set('Litige résolu');
          this.load();
        },
        error: (err) => this.error.set(apiError(err, 'Résolution impossible')),
      });
  }

  protected readonly money = money;
  protected readonly statusClass = statusClass;
}
