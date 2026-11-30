import { DatePipe } from '@angular/common';
import { Component, Input, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LigneAudit, MembreAdmin } from '../../modeles/admin';
import { messageErreur } from '../../outils/format';
import { AdminService } from '../../services/admin.service';

// Onglet "Journal" : les 100 dernières actions tracées par AuditInterceptor et AdminService (GET /api/audit).
@Component({
  selector: 'app-admin-journal',
  imports: [FormsModule, DatePipe],
  templateUrl: './admin-journal.html',
})
export class AdminJournal implements OnInit {
  private adminService = inject(AdminService);

  // Sert seulement à afficher un nom à la place d'un identifiant
  @Input() set membres(liste: MembreAdmin[]) {
    this.noms.set(new Map(liste.map((m) => [m.id, `${m.prenom} ${m.nom}`])));
  }

  noms = signal(new Map<number, string>());
  lignes = signal<LigneAudit[]>([]);
  filtreAction = signal('');
  erreursSeulement = signal(false);
  chargement = signal(true);
  erreur = signal('');

  actions = computed(() => [...new Set(this.lignes().map((l) => l.action))].sort());

  lignesAffichees = computed(() =>
    this.lignes().filter((l) =>
      (!this.filtreAction() || l.action === this.filtreAction())
      && (!this.erreursSeulement() || (l.statutHttp ?? 0) >= 400)),
  );

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.erreur.set('');
    this.adminService.journal().subscribe({
      next: (lignes) => {
        this.lignes.set(lignes);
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
