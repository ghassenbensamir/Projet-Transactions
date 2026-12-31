import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { apiError } from '../core/format';
import { MATERIAL_IMPORTS } from '../core/material';
import { ContractInfo, VerificationResult } from '../core/models';

@Component({
  selector: 'app-contract-page',
  imports: [CommonModule, RouterLink, ...MATERIAL_IMPORTS],
  template: `
    <p><a routerLink="/rentals">← Retour à mes locations</a></p>
    @if (error()) { <div class="error-box">{{ error() }}</div> }
    @if (message()) { <div class="success-box">{{ message() }}</div> }
    @if (contract(); as c) {
      <div class="page-header">
        <h1>Contrat {{ c.contractNumber }}</h1>
      </div>
      <mat-card>
        <mat-card-content>
          <p>
            Signé cryptographiquement le {{ c.signedAt | date: 'dd/MM/yyyy HH:mm' }} (UTC)
            · horodaté par la TSA le {{ c.tsaTime | date: 'dd/MM/yyyy HH:mm' }} (UTC)
          </p>
          <p class="muted" style="word-break: break-all;">Empreinte SHA-256 : {{ c.sha256Hex }}</p>
          <p class="muted" style="word-break: break-all;">Empreinte du certificat : {{ c.certFingerprint }}</p>
          <p class="muted">PDF disponible : {{ c.pdfAvailable ? 'oui' : 'non' }}</p>
          <div class="row">
            <button mat-flat-button color="primary" (click)="download()">Télécharger le PDF</button>
            <button mat-flat-button color="accent" (click)="verify()">Vérifier la signature</button>
            <button mat-stroked-button (click)="accept()">J'accepte ce contrat</button>
          </div>
          <h3>Acceptations des parties</h3>
          @if (c.acceptances.length === 0) {
            <p class="muted">Aucune acceptation enregistrée pour le moment.</p>
          }
          @for (a of c.acceptances; track a.userId) {
            <p>Utilisateur {{ a.userId.slice(0, 8) }} — accepté le
              {{ a.acceptedAt | date: 'dd/MM/yyyy HH:mm:ss' }} (IP {{ a.ipAddress || '-' }})</p>
          }
        </mat-card-content>
      </mat-card>

      @if (verification(); as v) {
        <mat-card style="margin-top: 18px;">
          <mat-card-content>
            <h2>
              Résultat :
              <span [class]="v.valid ? 'check-ok' : 'check-bad'">
                {{ v.valid ? 'CONTRAT VALIDE' : 'CONTRAT INVALIDE' }}
              </span>
            </h2>
            @for (check of v.checks; track check.name) {
              <div class="line-item">
                <div>
                  <strong>{{ label(check.name) }} :</strong>
                  <span [class]="check.valid ? 'check-ok' : 'check-bad'">{{ check.valid ? '✔ valide' : '✘ invalide' }}</span>
                  <div class="muted">{{ check.detail }}</div>
                </div>
              </div>
            }
            <p class="muted">
              Toute modification d'un octet du PDF invalide l'empreinte : la signature ne correspond plus
              au document.
            </p>
          </mat-card-content>
        </mat-card>
      }
    }
  `,
})
export class ContractPage {
  private readonly api = inject(ApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly id = this.route.snapshot.paramMap.get('id')!;

  readonly contract = signal<ContractInfo | null>(null);
  readonly verification = signal<VerificationResult | null>(null);
  readonly error = signal('');
  readonly message = signal('');

  constructor() {
    this.load();
  }

  load(): void {
    this.api.get<ContractInfo>('/api/contracts/' + this.id).subscribe({
      next: (contract) => this.contract.set(contract),
      error: (err) => this.error.set(apiError(err, 'Contrat introuvable')),
    });
  }

  accept(): void {
    this.error.set('');
    this.api.post('/api/contracts/' + this.id + '/accept').subscribe({
      next: () => {
        this.message.set('Votre acceptation a été enregistrée');
        this.load();
      },
      error: (err) => this.error.set(apiError(err, 'Acceptation impossible')),
    });
  }

  verify(): void {
    this.error.set('');
    this.api.get<VerificationResult>('/api/contracts/' + this.id + '/verify').subscribe({
      next: (result) => this.verification.set(result),
      error: (err) => this.error.set(apiError(err, 'Vérification impossible')),
    });
  }

  download(): void {
    this.error.set('');
    this.api.download('/api/contracts/' + this.id + '/pdf').subscribe({
      next: (blob) => {
        const url = URL.createObjectURL(blob);
        const anchor = document.createElement('a');
        anchor.href = url;
        anchor.download = 'contrat-' + (this.contract()?.contractNumber ?? this.id) + '.pdf';
        anchor.click();
        URL.revokeObjectURL(url);
      },
      error: (err) => this.error.set(apiError(err, 'Téléchargement impossible')),
    });
  }

  label(name: string): string {
    switch (name) {
      case 'hash':
        return 'Empreinte SHA-256';
      case 'signature':
        return 'Signature RSA';
      case 'timestamp':
        return 'Horodatage TSA';
      case 'certificate':
        return 'Certificat';
      default:
        return name;
    }
  }
}

