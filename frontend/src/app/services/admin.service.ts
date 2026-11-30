import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { LigneAudit, MembreAdmin, PageJournal, Statistiques, VueJournal } from '../modeles/admin';
import { Role } from '../modeles/session';

// Appels de l'espace administrateur. Le backend répond 403 si on n'est pas admin.
@Injectable({ providedIn: 'root' })
export class AdminService {
  private http = inject(HttpClient);

  // GET /api/admin/membres : comptes actifs et suspendus, avec leur activité
  membres(): Observable<MembreAdmin[]> {
    return this.http.get<MembreAdmin[]>('/api/admin/membres');
  }

  // PATCH /api/admin/membres/{id}/role
  changerRole(id: number, role: Role): Observable<void> {
    return this.http.patch<void>(`/api/admin/membres/${id}/role`, { role });
  }

  // PATCH /api/admin/membres/{id}/statut : suspendre ou réactiver
  changerStatut(id: number, statut: 'ACTIF' | 'SUSPENDU'): Observable<void> {
    return this.http.patch<void>(`/api/admin/membres/${id}/statut`, { statut });
  }

  // DELETE /api/admin/membres/{id} : suppression logique
  supprimer(id: number): Observable<void> {
    return this.http.delete<void>(`/api/admin/membres/${id}`);
  }

  // GET /api/admin/statistiques
  statistiques(): Observable<Statistiques> {
    return this.http.get<Statistiques>('/api/admin/statistiques');
  }

  journal(vue: VueJournal, jours: number, avantId: number | null): Observable<PageJournal> {
    return this.http.get<LigneAudit[]>('/api/audit', {
      params: { vue, jours, avantId: avantId ?? 0, taille: 25 },
      observe: 'response',
    }).pipe(map((reponse) => ({
      lignes: reponse.body ?? [],
      prochainCurseur: Number(reponse.headers.get('X-Prochain-Curseur')) || null,
    })));
  }
}
