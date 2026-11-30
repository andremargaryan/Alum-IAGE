import { DatePipe } from '@angular/common';
import { Component, Input, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Subscription } from 'rxjs';
import { LigneAudit, MembreAdmin, VueJournal } from '../../modeles/admin';
import { messageErreur } from '../../outils/format';
import { AdminService } from '../../services/admin.service';

@Component({
  selector: 'app-admin-journal',
  imports: [FormsModule, DatePipe],
  templateUrl: './admin-journal.html',
  styleUrl: './admin-journal.scss',
})
export class AdminJournal implements OnInit, OnDestroy {
  private adminService = inject(AdminService);
  private requete?: Subscription;

  // Sert seulement à afficher un nom à la place d'un identifiant
  @Input() set membres(liste: MembreAdmin[]) {
    this.noms.set(new Map(liste.map((m) => [m.id, `${m.prenom} ${m.nom}`])));
  }

  noms = signal(new Map<number, string>());
  lignes = signal<LigneAudit[]>([]);
  vue = signal<VueJournal>('ACTIVITE');
  jours = signal(7);
  prochainCurseur = signal<number | null>(null);
  chargement = signal(true);
  erreur = signal('');

  libellesActions: Record<string, string> = {
    REQUETE_API: 'Requête API',
    USER_CREATED: 'Compte créé',
    ROLE_MODIFIE: 'Rôle modifié',
    STATUT_MODIFIE: 'Statut modifié',
    COMPTE_SUPPRIME: 'Compte supprimé',
  };

  ngOnInit(): void {
    this.charger();
  }

  ngOnDestroy(): void {
    this.requete?.unsubscribe();
  }

  charger(suite = false): void {
    const avantId = suite ? this.prochainCurseur() : null;
    if (suite && (this.chargement() || avantId === null)) return;

    this.requete?.unsubscribe();
    if (!suite) {
      this.lignes.set([]);
      this.prochainCurseur.set(null);
    }
    this.chargement.set(true);
    this.erreur.set('');
    this.requete = this.adminService.journal(this.vue(), this.jours(), avantId).subscribe({
      next: (page) => {
        this.lignes.update((lignes) => [...lignes, ...page.lignes]);
        this.prochainCurseur.set(page.prochainCurseur);
        this.chargement.set(false);
      },
      error: (erreur) => {
        this.erreur.set(messageErreur(erreur, 'Impossible de charger le journal.'));
        this.chargement.set(false);
      },
    });
  }

  qui(ligne: LigneAudit): string {
    if (ligne.userId === null) return 'Anonyme';
    return this.noms().get(ligne.userId) ?? `Compte n°${ligne.userId}`;
  }

  // Le code HTTP est toujours écrit en clair : la couleur ne fait que le souligner
  teinteStatut(statut: number | null): string {
    if (statut === null) return 'gris';
    if (statut >= 500) return 'rouge';
    if (statut >= 400) return 'ambre';
    return 'vert';
  }
}
