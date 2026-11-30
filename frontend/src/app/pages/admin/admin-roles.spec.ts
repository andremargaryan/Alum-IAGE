import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { MembreAdmin } from '../../modeles/admin';
import { AdminRoles } from './admin-roles';

function membre(id: number, role: MembreAdmin['role'], activite: Partial<MembreAdmin> = {}): MembreAdmin {
  return {
    id, prenom: 'P' + id, nom: 'N' + id, email: `m${id}@alumni.test`, ville: 'Paris', role, statut: 'ACTIF',
    createdAt: '2026-10-01T10:00:00', evenementsOrganises: 0, sujetsPublies: 0, commentaires: 0, inscriptions: 0,
    ...activite,
  };
}

describe('AdminRoles (audit des rôles)', () => {
  function creer(membres: MembreAdmin[]) {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideRouter([])] });
    const fixture = TestBed.createComponent(AdminRoles);
    fixture.componentRef.setInput('membres', membres);
    return fixture.componentInstance;
  }

  it('signale un administrateur unique', () => {
    const audit = creer([membre(1, 'ADMIN'), membre(2, 'ORGANISATEUR', { evenementsOrganises: 2 }), membre(3, 'ETUDIANT')]);
    expect(audit.verifications().some((v) => v.niveau === 'attention' && v.titre === 'Un seul administrateur')).toBe(true);
  });

  it('propose les étudiants actifs et repère les organisateurs sans événement', () => {
    const audit = creer([
      membre(1, 'ADMIN'),
      membre(2, 'ORGANISATEUR'),                                   // aucun événement
      membre(3, 'ETUDIANT', { inscriptions: 6, commentaires: 3 }), // score 9
      membre(4, 'ETUDIANT', { inscriptions: 1 }),                  // score 1
    ]);
    expect(audit.organisateursInactifs().map((m) => m.id)).toEqual([2]);
    expect(audit.candidats().map((c) => c.membre.id)).toEqual([3]);
  });

  it('ne compte pas les comptes suspendus dans la répartition', () => {
    const audit = creer([membre(1, 'ADMIN'), { ...membre(2, 'ETUDIANT'), statut: 'SUSPENDU' }]);
    expect(audit.actifs().length).toBe(1);
    expect(audit.repartition().find((r) => r.role === 'ADMIN')?.pourcentage).toBe(100);
  });
});
