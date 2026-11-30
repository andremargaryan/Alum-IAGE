import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { vi } from 'vitest';
import { Session } from '../modeles/session';
import { AuthService } from '../services/auth.service';
import { SessionService } from '../services/session.service';
import { jetonInterceptor } from './jeton.interceptor';

const membre: Session = {
  token: 'ancien-jeton',
  expireDansMinutes: 120,
  userId: 2,
  nom: 'Martin',
  prenom: 'Léa',
  email: 'lea@alumni.test',
  role: 'ETUDIANT',
  ville: null,
  resterConnecte: true,
};

describe('jetonInterceptor', () => {
  let http: HttpClient;
  let api: HttpTestingController;
  let session: SessionService;
  const navigate = vi.fn();
  const nonAutorise = { status: 401, statusText: 'Unauthorized' };

  beforeEach(() => {
    localStorage.clear();
    navigate.mockClear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([jetonInterceptor])),
        provideHttpClientTesting(),
        { provide: Router, useValue: { navigate } },
      ],
    });
    http = TestBed.inject(HttpClient);
    api = TestBed.inject(HttpTestingController);
    session = TestBed.inject(SessionService);
  });

  afterEach(() => api.verify());

  it('partage un renouvellement entre deux requêtes puis les rejoue avec le nouveau JWT', () => {
    session.ouvrir(membre);
    http.get('/api/events').subscribe();
    http.get('/api/posts').subscribe();
    api.expectOne('/api/events').flush(null, nonAutorise);
    api.expectOne('/api/posts').flush(null, nonAutorise);

    const renouvellement = api.expectOne('/api/auth/refresh');
    expect(renouvellement.request.headers.has('Authorization')).toBe(false);
    renouvellement.flush({ ...membre, token: 'nouveau-jeton' });

    for (const route of ['/api/events', '/api/posts']) {
      const requete = api.expectOne(route);
      expect(requete.request.headers.get('Authorization')).toBe('Bearer nouveau-jeton');
      requete.flush([]);
    }
    expect(session.jeton()).toBe('nouveau-jeton');
    expect(navigate).not.toHaveBeenCalled();
  });

  it('renvoie vers la connexion si le renouvellement est refusé', () => {
    session.ouvrir(membre);
    http.get('/api/events').subscribe({ error: () => {} });
    api.expectOne('/api/events').flush(null, nonAutorise);
    api.expectOne('/api/auth/refresh').flush(null, nonAutorise);

    expect(session.estConnecte()).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/connexion']);
  });

  it('garde le comportement des sessions existantes sans renouvellement', () => {
    session.ouvrir({ ...membre, resterConnecte: undefined });
    http.get('/api/events').subscribe({ error: () => {} });
    api.expectOne('/api/events').flush(null, nonAutorise);

    api.expectNone('/api/auth/refresh');
    expect(session.estConnecte()).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/connexion']);
  });

  it('ignore un renouvellement reçu après la déconnexion', () => {
    session.ouvrir(membre);
    http.get('/api/events').subscribe({ error: () => {} });
    api.expectOne('/api/events').flush(null, nonAutorise);
    const renouvellement = api.expectOne('/api/auth/refresh');
    TestBed.inject(AuthService).deconnecter().subscribe();
    api.expectOne('/api/auth/logout').flush(null, { status: 204, statusText: 'No Content' });
    renouvellement.flush({ ...membre, token: 'nouveau-jeton' });

    api.expectNone('/api/events');
    expect(session.estConnecte()).toBe(false);
  });
});
