import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, of, switchMap, throwError } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { SessionService } from '../services/session.service';

export const jetonInterceptor: HttpInterceptorFn = (requete, suivant) => {
  // Les routes d'authentification utilisent le formulaire ou le cookie.
  if (requete.url.startsWith('/api/auth/')) {
    return suivant(requete);
  }

  const auth = inject(AuthService);
  const session = inject(SessionService);
  const router = inject(Router);
  const sessionInitiale = session.utilisateur();
  if (!sessionInitiale) {
    return suivant(requete);
  }

  const version = session.versionConnexion;
  const avecJeton = (jeton: string) =>
    requete.clone({ setHeaders: { Authorization: `Bearer ${jeton}` } });

  const traiterErreur = (erreur: HttpErrorResponse) => {
    if (erreur.status === 401 && session.versionConnexion === version) {
      session.fermer();
      router.navigate(['/connexion']);
    }
    return throwError(() => erreur);
  };

  return suivant(avecJeton(sessionInitiale.token)).pipe(
    catchError((erreur: HttpErrorResponse) => {
      const sessionActuelle = session.utilisateur();
      if (erreur.status !== 401 || session.versionConnexion !== version || !sessionActuelle?.resterConnecte) {
        return traiterErreur(erreur);
      }

      // Un autre appel a peut-être déjà renouvelé la session pendant cette requête.
      const renouvellement = sessionActuelle.token === sessionInitiale.token
        ? auth.renouveler()
        : of(sessionActuelle);
      return renouvellement.pipe(
        switchMap((nouvelleSession) => suivant(avecJeton(nouvelleSession.token))),
        catchError(traiterErreur),
      );
    }),
  );
};
