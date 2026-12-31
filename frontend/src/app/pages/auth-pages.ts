import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { apiError } from '../core/format';
import { MATERIAL_IMPORTS } from '../core/material';

@Component({
  selector: 'app-login-page',
  imports: [CommonModule, FormsModule, RouterLink, ...MATERIAL_IMPORTS],
  template: `
    <mat-card class="auth-card">
      <mat-card-header>
        <mat-card-title>Connexion</mat-card-title>
      </mat-card-header>
      <mat-card-content>
        @if (error()) { <div class="error-box">{{ error() }}</div> }
        <div class="form-grid" style="grid-template-columns: 1fr;">
          <label>Email<input type="email" [(ngModel)]="email" autocomplete="username" /></label>
          <label>Mot de passe<input type="password" [(ngModel)]="password" autocomplete="current-password" (keyup.enter)="submit()" /></label>
        </div>
        <div class="row" style="margin-top: 16px;">
          <button mat-flat-button color="primary" (click)="submit()" [disabled]="loading()">Se connecter</button>
          <span class="spacer"></span>
          <a routerLink="/register">Créer un compte</a>
        </div>
        <p class="muted" style="margin-top: 16px;">
          Comptes de démonstration : buyer@&#64;markethub.local, seller&#64;markethub.local,
          lender&#64;markethub.local / mot de passe <code>Demo1234!</code>
        </p>
      </mat-card-content>
    </mat-card>
  `,
})
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  email = '';
  password = '';
  readonly error = signal('');
  readonly loading = signal(false);

  submit(): void {
    this.loading.set(true);
    this.error.set('');
    this.auth.login(this.email.trim(), this.password).subscribe({
      next: () => {
        const returnUrl = this.route.snapshot.queryParamMap.get('returnUrl') || '/';
        this.router.navigateByUrl(returnUrl);
      },
      error: (err) => {
        this.loading.set(false);
        this.error.set(apiError(err, 'Connexion impossible'));
      },
    });
  }
}

@Component({
  selector: 'app-register-page',
  imports: [CommonModule, FormsModule, RouterLink, ...MATERIAL_IMPORTS],
  template: `
    <mat-card class="auth-card">
      <mat-card-header>
        <mat-card-title>Créer un compte</mat-card-title>
      </mat-card-header>
      <mat-card-content>
        @if (error()) { <div class="error-box">{{ error() }}</div> }
        @if (message()) { <div class="success-box">{{ message() }}</div> }
        <div class="form-grid" style="grid-template-columns: 1fr;">
          <label>Nom complet<input type="text" [(ngModel)]="fullName" /></label>
          <label>Email<input type="email" [(ngModel)]="email" autocomplete="username" /></label>
          <label>Mot de passe (8 caractères minimum)<input type="password" [(ngModel)]="password" autocomplete="new-password" /></label>
          <label>Profil
            <select [(ngModel)]="role">
              <option value="BUYER">Acheteur</option>
              <option value="SELLER">Vendeur (peut aussi acheter) — validation admin requise</option>
              <option value="LENDER">Loueur (peut aussi acheter) — validation admin requise</option>
            </select>
          </label>
        </div>
        <div class="row" style="margin-top: 16px;">
          <button mat-flat-button color="primary" (click)="submit()" [disabled]="loading()">S'inscrire</button>
          <span class="spacer"></span>
          <a routerLink="/login">J'ai déjà un compte</a>
        </div>
      </mat-card-content>
    </mat-card>
  `,
})
export class RegisterPage {
  private readonly auth = inject(AuthService);
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);

  fullName = '';
  email = '';
  password = '';
  role: 'BUYER' | 'SELLER' | 'LENDER' = 'BUYER';
  readonly error = signal('');
  readonly message = signal('');
  readonly loading = signal(false);

  submit(): void {
    this.loading.set(true);
    this.error.set('');
    this.message.set('');
    const roles = this.role === 'BUYER' ? ['BUYER'] : ['BUYER', this.role];
    this.auth.register(this.fullName, this.email.trim(), this.password, roles).subscribe({
      next: () => {
        this.auth.login(this.email.trim(), this.password).subscribe({
          next: (response) => {
            this.loading.set(false);
            if (response.user.status === 'PENDING') {
              this.message.set(
                'Compte créé. Votre compte vendeur/loueur est en attente de validation par un administrateur.',
              );
            } else {
              this.router.navigate(['/']);
            }
          },
          error: (err) => {
            this.loading.set(false);
            this.error.set(apiError(err, 'Connexion automatique impossible'));
          },
        });
      },
      error: (err) => {
        this.loading.set(false);
        this.error.set(apiError(err, 'Inscription impossible'));
      },
    });
  }
}

