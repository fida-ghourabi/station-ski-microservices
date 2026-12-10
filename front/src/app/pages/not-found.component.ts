import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  standalone: true,
  imports: [RouterLink],
  template: `
    <section class="empty-panel not-found">
      <span class="empty-icon">404</span>
      <h1>Page introuvable</h1>
      <p>Cette rubrique n’existe pas. Revenez au tableau de bord.</p>
      <a class="button button-primary" routerLink="/dashboard">Retour au tableau de bord</a>
    </section>
  `,
})
export class NotFoundComponent {}
