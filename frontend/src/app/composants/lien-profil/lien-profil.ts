import { Component, Input } from '@angular/core';
import { RouterLink } from '@angular/router';

// Rend cliquable tout ce qu'on met dedans (nom, avatar...) : un clic ouvre la fiche
// de la personne dans l'annuaire (/annuaire?membre=ID). Utilisé partout où un membre apparaît.
@Component({
  selector: 'app-lien-profil',
  imports: [RouterLink],
  template: `
    <a class="lien-profil" routerLink="/annuaire" [queryParams]="{ membre: userId }"
       [attr.title]="'Voir le profil'" (click)="$event.stopPropagation()">
      <ng-content />
    </a>
  `,
  styles: `
    :host { display: inline-flex; min-width: 0; }
    .lien-profil {
      display: inline-flex;
      align-items: center;
      gap: inherit;
      min-width: 0;
      color: inherit;
      text-decoration: none;
      border-radius: 10px;
    }
    .lien-profil:hover { text-decoration: underline; text-underline-offset: 3px; }
    .lien-profil:focus-visible { outline: 2px solid var(--encre); outline-offset: 2px; }
  `,
})
export class LienProfil {
  @Input({ required: true }) userId!: number;
}
