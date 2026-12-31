import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { MATERIAL_IMPORTS } from '../core/material';

@Component({
  selector: 'app-checkout-result-page',
  imports: [CommonModule, RouterLink, ...MATERIAL_IMPORTS],
  template: `
    <mat-card class="auth-card" style="max-width: 640px;">
      <mat-card-content>
        @if (success) {
          <mat-icon class="result-icon">check_circle</mat-icon>
          <h1>Merci, paiement reçu</h1>
          <div class="info-box">
            La confirmation peut prendre quelques secondes. Inutile de payer une seconde fois.
          </div>
          @if (kind === 'rent') {
            <p>
              Pour finaliser la location, réglez la <strong>caution</strong> (pré-autorisation) depuis
              « Mes locations » : l'objet ne sera remis qu'une fois la caution autorisée.
            </p>
            <a mat-flat-button color="primary" routerLink="/rentals">Mes locations</a>
          }
          @if (kind === 'deposit') {
            <p>La pré-autorisation de la caution a été traitée. Consultez l'état de la location.</p>
            <a mat-flat-button color="primary" routerLink="/rentals">Mes locations</a>
          }
          @if (kind === 'order') {
            <p>Suivez l’état de votre commande dans « Mes commandes ».</p>
            <a mat-flat-button color="primary" routerLink="/orders">Mes commandes</a>
          }
        } @else {
          <mat-icon class="result-icon">cancel</mat-icon>
          <h1>Paiement annulé</h1>
          <div class="error-box">Aucun montant n’a été prélevé. Une commande non payée reste en attente dans « Mes commandes », où vous pouvez l’annuler.</div>
          <div class="row">
            <a mat-flat-button color="primary" routerLink="/orders">Mes commandes</a>
            <a mat-stroked-button routerLink="/rentals">Mes locations</a>
          </div>
        }
      </mat-card-content>
    </mat-card>
  `,
})
export class CheckoutResultPage {
  private readonly route = inject(ActivatedRoute);
  readonly kind = this.route.snapshot.queryParamMap.get('kind') ?? '';
  readonly reference = this.route.snapshot.queryParamMap.get('reference') ?? '';
  readonly success = this.route.snapshot.url.map((segment) => segment.path).includes('success');
}
