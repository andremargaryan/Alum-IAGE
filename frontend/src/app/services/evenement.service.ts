import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { catchError, map, merge, Observable, of } from 'rxjs';
import { Evenement, MonInscription, NouvelEvenement, Participants } from '../modeles/evenement';

@Injectable({ providedIn: 'root' })
export class EvenementService {
  private http = inject(HttpClient);

  // GET /api/events?motCle=... : les événements à venir
  lister(motCle = ''): Observable<Evenement[]> {
    let params = new HttpParams();
    if (motCle.trim()) {
      params = params.set('motCle', motCle.trim());
    }
    return this.http.get<Evenement[]>('/api/events', { params });
  }

  detail(id: number): Observable<Evenement> {
    return this.http.get<Evenement>(`/api/events/${id}`);
  }

  // POST /api/events : réservé aux organisateurs et aux admins
  creer(evenement: NouvelEvenement): Observable<Evenement> {
    return this.http.post<Evenement>('/api/events', evenement);
  }

  // GET /api/events/{id}/inscriptions/me
  monInscription(evenementId: number): Observable<MonInscription> {
    return this.http.get<MonInscription>(`/api/events/${evenementId}/inscriptions/me`);
  }

  statutsInscription(evenements: Evenement[]): Observable<{ id: number; inscription: MonInscription | null }> {
    const requetes = evenements.map(({ id }) => this.monInscription(id).pipe(
      map((inscription) => ({ id, inscription })),
      catchError(() => of({ id, inscription: null })),
    ));
    return merge(...requetes);
  }

  // POST /api/events/{id}/inscriptions : inscrit, ou place en file d'attente si complet
  inscrire(evenementId: number): Observable<MonInscription> {
    return this.http.post<MonInscription>(`/api/events/${evenementId}/inscriptions`, {});
  }

  // DELETE /api/events/{id}/inscriptions
  desinscrire(evenementId: number): Observable<void> {
    return this.http.delete<void>(`/api/events/${evenementId}/inscriptions`);
  }

  // PUT /api/events/{id} : réservé à l'organisateur de l'événement et aux admins
  modifier(id: number, evenement: NouvelEvenement): Observable<Evenement> {
    return this.http.put<Evenement>(`/api/events/${id}`, evenement);
  }

  // DELETE /api/events/{id} : annulation (l'événement passe en ANNULE), organisateur ou admin
  annuler(id: number): Observable<void> {
    return this.http.delete<void>(`/api/events/${id}`);
  }

  // GET /api/events/{id}/inscriptions : qui vient, et combien attendent
  participants(id: number): Observable<Participants> {
    return this.http.get<Participants>(`/api/events/${id}/inscriptions`);
  }
}
