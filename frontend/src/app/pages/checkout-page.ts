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
          <h1>Paiement en cours de confirmation</h1>
          <div class="info-box">
            Stripe a bien traité votre paiement. MarketHub confirme la transaction via le webhook
            sécurisé ; la mise à jour peut prendre quelques secondes.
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
            <p>Votre commande passe à l'état payée dès confirmation du webhook.</p>
            <a mat-flat-button color="primary" routerLink="/orders">Mes commandes</a>
          }
        } @else {
          <h1>Paiement annulé</h1>
          <div class="error-box">Aucun montant ne sera prélevé. Vous pouvez reprendre votre paiement depuis votre panier ou vos locations.</div>
          <div class="row">
            <a mat-flat-button color="primary" routerLink="/cart">Retour au panier</a>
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
