import { Component, ElementRef, Input, OnDestroy, ViewChild, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import { ApercuProfil } from '../../modeles/utilisateur';
import { initiales, teinteAvatar } from '../../outils/format';
import { UtilisateurService } from '../../services/utilisateur.service';
import { Avatar } from '../avatar/avatar';

let prochainApercu = 0;

// Rend cliquable tout ce qu'on met dedans (nom, avatar...) : un clic ouvre la fiche
// de la personne dans l'annuaire (/annuaire?membre=ID). Utilisé partout où un membre apparaît.
@Component({
  selector: 'app-lien-profil',
  imports: [RouterLink, Avatar],
  templateUrl: './lien-profil.html',
  styleUrl: './lien-profil.scss',
  host: {
    '(mouseenter)': 'survoler()',
    '(mouseleave)': 'quitter()',
  },
})
export class LienProfil implements OnDestroy {
  private utilisateurService = inject(UtilisateurService);
  private delai?: ReturnType<typeof setTimeout>;
  private requete?: Subscription;
  private survole = false;

  @Input({ required: true }) userId!: number;
  @Input() libelle = '';
  @ViewChild('lien', { static: true }) lien!: ElementRef<HTMLAnchorElement>;
  @ViewChild('fenetre', { static: true }) fenetre!: ElementRef<HTMLElement>;

  idApercu = `apercu-profil-${++prochainApercu}`;
  apercu = signal<ApercuProfil | null>(null);
  erreur = signal(false);
  initiales = initiales;
  teinteAvatar = teinteAvatar;

  survoler(): void {
    this.survole = true;
    this.delai = setTimeout(() => this.ouvrir(), 350);
  }

  quitter(): void {
    this.survole = false;
    clearTimeout(this.delai);
    if (!this.lien.nativeElement.matches(':focus-visible')) this.fermer();
  }

  auFocus(): void {
    if (this.lien.nativeElement.matches(':focus-visible')) this.ouvrir();
  }

  aLaPerteDuFocus(): void {
    if (!this.survole) this.fermer();
  }

  fermer(): void {
    clearTimeout(this.delai);
    this.requete?.unsubscribe();
    const fenetre = this.fenetre.nativeElement;
    if (fenetre.hidePopover && fenetre.matches(':popover-open')) fenetre.hidePopover();
  }

  aLaFermeture(): void {
    if (this.fenetre.nativeElement.matches(':popover-open')) return;
    this.requete?.unsubscribe();
    this.apercu.set(null);
  }

  ngOnDestroy(): void {
    this.fermer();
  }

  private ouvrir(): void {
    const fenetre = this.fenetre.nativeElement;
    if (!fenetre.showPopover || fenetre.matches(':popover-open')) return;

    this.apercu.set(null);
    this.erreur.set(false);
    fenetre.showPopover({ source: this.lien.nativeElement });
    this.requete = this.utilisateurService.apercu(this.userId).subscribe({
      next: (apercu) => this.apercu.set(apercu),
      error: () => this.erreur.set(true),
    });
  }
}
