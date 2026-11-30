import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { finalize, Observable, shareReplay, tap } from 'rxjs';
import { Session } from '../modeles/session';
import { NouvelUtilisateur, Utilisateur } from '../modeles/utilisateur';
import { SessionService } from './session.service';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);
  private session = inject(SessionService);
  private renouvellement?: { version: number; requete: Observable<Session> };

  // POST /api/auth/login : si la connexion réussit, on garde la session.
  connecter(email: string, motDePasse: string, resterConnecte = false): Observable<Session> {
    return this.http
      .post<Session>('/api/auth/login', { email, motDePasse, resterConnecte })
      .pipe(tap((session) => this.session.ouvrir(session)));
  }

  renouveler(): Observable<Session> {
    const version = this.session.versionConnexion;
    if (this.renouvellement?.version === version) {
      return this.renouvellement.requete;
    }

    const userId = this.session.utilisateur()?.userId;
    const requete = this.http.post<Session>('/api/auth/refresh', {}).pipe(
      tap((session) => {
        if (this.session.versionConnexion !== version || session.userId !== userId) {
          throw new HttpErrorResponse({ status: 401 });
        }
        this.session.actualiser(session);
      }),
      finalize(() => {
        if (this.renouvellement?.version === version) {
          this.renouvellement = undefined;
        }
      }),
      shareReplay(1),
    );
    this.renouvellement = { version, requete };
    return requete;
  }

  // POST /users : crée le compte (route publique).
  inscrire(compte: NouvelUtilisateur): Observable<Utilisateur> {
    return this.http.post<Utilisateur>('/users', compte);
  }

  deconnecter(): Observable<void> {
    return this.http.post<void>('/api/auth/logout', {}).pipe(tap(() => this.session.fermer()));
  }
}
