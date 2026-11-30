import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute } from '@angular/router';
import { MembreAdmin } from '../../modeles/admin';
import { messageErreur } from '../../outils/format';
import { AdminService } from '../../services/admin.service';
import { AdminJournal } from './admin-journal';
import { AdminMembres } from './admin-membres';
import { AdminRoles } from './admin-roles';
import { AdminStatistiques } from './admin-statistiques';

type Onglet = 'membres' | 'roles' | 'statistiques' | 'journal';

// Page /admin : quatre onglets. La liste des membres est chargée une fois ici
// et partagée avec les onglets qui en ont besoin (@Input). Quand un onglet modifie
// un membre, il le signale (@Output "modifie") et on recharge la liste.
@Component({
  selector: 'app-admin',
  imports: [AdminMembres, AdminRoles, AdminStatistiques, AdminJournal],
  templateUrl: './admin.html',
  styleUrl: './admin.scss',
})
export class Admin implements OnInit {
  private adminService = inject(AdminService);
  private route = inject(ActivatedRoute);
  private destruction = inject(DestroyRef);

  onglets: { id: Onglet; libelle: string }[] = [
    { id: 'membres', libelle: 'Membres' },
    { id: 'roles', libelle: 'Audit des rôles' },
    { id: 'statistiques', libelle: 'Statistiques' },
    { id: 'journal', libelle: 'Journal' },
  ];
  onglet = signal<Onglet>('membres');
  membreCible = signal<number | null>(null);

  membres = signal<MembreAdmin[]>([]);
  chargement = signal(true);
  erreur = signal('');

  ngOnInit(): void {
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destruction)).subscribe((parametres) => {
      const id = Number(parametres.get('membre'));
      const cible = Number.isSafeInteger(id) && id > 0 ? id : null;
      this.membreCible.set(cible);
      if (cible !== null) this.onglet.set('membres');
    });
    this.charger();
  }

  // GET /api/admin/membres
  charger(): void {
    this.erreur.set('');
    this.adminService.membres().subscribe({
      next: (liste) => {
        this.membres.set(liste);
        this.chargement.set(false);
      },
      error: (erreur) => {
        this.erreur.set(messageErreur(erreur, 'Impossible de charger les membres.'));
        this.chargement.set(false);
      },
    });
  }
}
