import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Statistiques } from '../../modeles/admin';
import { messageErreur } from '../../outils/format';
import { AdminService } from '../../services/admin.service';

// Une barre horizontale : son libellé, sa valeur et sa longueur (en % de la plus grande valeur)
interface Barre {
  libelle: string;
  valeur: number;
  largeur: number;
}

// Onglet "Statistiques" : chiffres clés calculés par le backend (GET /api/admin/statistiques).
@Component({
  selector: 'app-admin-statistiques',
  imports: [RouterLink],
  templateUrl: './admin-statistiques.html',
})
export class AdminStatistiques implements OnInit {
  private adminService = inject(AdminService);

  stats = signal<Statistiques | null>(null);
  erreur = signal('');

  ngOnInit(): void {
    this.adminService.statistiques().subscribe({
      next: (stats) => this.stats.set(stats),
      error: (erreur) => this.erreur.set(messageErreur(erreur, 'Impossible de charger les statistiques.')),
    });
  }

  // { "Paris": 14, "Lyon": 4 } -> barres triées, limitées aux "max" premières
  barres(valeurs: Record<string, number>, max = 8): Barre[] {
    const lignes = Object.entries(valeurs).sort((a, b) => b[1] - a[1]).slice(0, max);
    const plusGrande = Math.max(1, ...lignes.map(([, v]) => v));
    return lignes.map(([libelle, valeur]) => ({ libelle, valeur, largeur: Math.round((valeur * 100) / plusGrande) }));
  }
}
