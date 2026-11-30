import { Component, EventEmitter, Input, Output, computed, inject, signal } from '@angular/core';
import { LienProfil } from '../../composants/lien-profil/lien-profil';
import { MembreAdmin } from '../../modeles/admin';
import { Role } from '../../modeles/session';
import { messageErreur, normaliserVille } from '../../outils/format';
import { AdminService } from '../../services/admin.service';

// Un point de contrôle de l'audit : son niveau, une phrase de constat et une piste d'action.
interface Verification {
  niveau: 'ok' | 'attention' | 'alerte';
  titre: string;
  detail: string;
}

// Seuils de l'audit, regroupés ici pour être faciles à expliquer et à ajuster.
const MEMBRES_PAR_ORGANISATEUR_CONSEILLE = 15;
const MEMBRES_PAR_ORGANISATEUR_MAX = 25;
const PART_ADMIN_MAX = 0.1;           // plus de 10 % d'admins : trop de comptes avec tous les droits
const SCORE_CANDIDAT = 8;            // activité à partir de laquelle un étudiant pourrait organiser
const MEMBRES_VILLE_SANS_ORGA = 3;   // une ville avec 3 membres ou plus mérite un organisateur local

// Onglet "Audit des rôles" : la répartition est-elle saine ? Les constats sont calculés
// dans le navigateur à partir de la liste des membres et de leur activité (GET /api/admin/membres).
@Component({
  selector: 'app-admin-roles',
  imports: [LienProfil],
  templateUrl: './admin-roles.html',
})
export class AdminRoles {
  private adminService = inject(AdminService);

  @Input({ required: true }) set membres(liste: MembreAdmin[]) {
    this.tous.set(liste);
  }
  @Output() modifie = new EventEmitter<void>();

  tous = signal<MembreAdmin[]>([]);
  enCours = signal<number | null>(null);
  erreur = signal('');

  // Seuls les comptes actifs comptent dans l'audit
  actifs = computed(() => this.tous().filter((m) => m.statut === 'ACTIF'));
  compte = (role: Role) => this.actifs().filter((m) => m.role === role).length;

  repartition = computed(() => {
    const total = Math.max(1, this.actifs().length);
    return [
      { role: 'ETUDIANT', libelle: 'Étudiants', nombre: this.compte('ETUDIANT') },
      { role: 'ORGANISATEUR', libelle: 'Organisateurs', nombre: this.compte('ORGANISATEUR') },
      { role: 'ADMIN', libelle: 'Administrateurs', nombre: this.compte('ADMIN') },
    ].map((ligne) => ({ ...ligne, pourcentage: Math.round((ligne.nombre * 100) / total) }));
  });

  // Organisateurs qui n'ont publié aucun événement : le rôle n'est peut-être plus utile
  organisateursInactifs = computed(() =>
    this.actifs().filter((m) => m.role === 'ORGANISATEUR' && m.evenementsOrganises === 0),
  );

  // Étudiants très actifs : de bons candidats pour devenir organisateurs
  candidats = computed(() =>
    this.actifs()
      .filter((m) => m.role === 'ETUDIANT')
      .map((m) => ({ membre: m, score: m.inscriptions + 2 * m.sujetsPublies + m.commentaires }))
      .filter((c) => c.score >= SCORE_CANDIDAT)
      .sort((a, b) => b.score - a.score)
      .slice(0, 6),
  );

  // Villes avec plusieurs membres mais aucun organisateur ni admin sur place
  villesSansOrganisateur = computed(() => {
    const parVille = new Map<string, { ville: string; membres: number; encadrants: number }>();
    for (const m of this.actifs()) {
      if (!m.ville) continue;
      const cle = normaliserVille(m.ville);
      const ligne = parVille.get(cle) ?? { ville: m.ville.trim(), membres: 0, encadrants: 0 };
      ligne.membres++;
      if (m.role !== 'ETUDIANT') ligne.encadrants++;
      parVille.set(cle, ligne);
    }
    return [...parVille.values()]
      .filter((v) => v.encadrants === 0 && v.membres >= MEMBRES_VILLE_SANS_ORGA)
      .sort((a, b) => b.membres - a.membres);
  });

  verifications = computed<Verification[]>(() => {
    const resultat: Verification[] = [];
    const etudiants = this.compte('ETUDIANT');
    const encadrants = this.compte('ORGANISATEUR') + this.compte('ADMIN');
    const admins = this.compte('ADMIN');
    const suspendus = this.tous().filter((m) => m.statut === 'SUSPENDU').length;

    // 1. Assez d'organisateurs pour animer le réseau ?
    const ratio = encadrants === 0 ? Infinity : etudiants / encadrants;
    if (ratio <= MEMBRES_PAR_ORGANISATEUR_CONSEILLE) {
      resultat.push({ niveau: 'ok', titre: `${Math.round(ratio)} membres par organisateur`,
        detail: `Bon encadrement (conseillé : ${MEMBRES_PAR_ORGANISATEUR_CONSEILLE} au plus).` });
    } else if (ratio <= MEMBRES_PAR_ORGANISATEUR_MAX) {
      resultat.push({ niveau: 'attention', titre: `${Math.round(ratio)} membres par organisateur`,
        detail: 'Encadrement un peu juste : pense à promouvoir un ou deux membres actifs.' });
    } else {
      resultat.push({ niveau: 'alerte', titre: encadrants === 0 ? 'Aucun organisateur' : `${Math.round(ratio)} membres par organisateur`,
        detail: 'Trop peu d\'organisateurs pour faire vivre le réseau : promeus des membres actifs.' });
    }

    // 2. Nombre d'administrateurs
    if (admins <= 1) {
      resultat.push({ niveau: 'attention', titre: admins === 1 ? 'Un seul administrateur' : 'Aucun administrateur actif',
        detail: 'Si ce compte est indisponible, plus personne ne peut gérer le site : nomme un second admin.' });
    } else if (admins / Math.max(1, this.actifs().length) > PART_ADMIN_MAX) {
      resultat.push({ niveau: 'alerte', titre: `${admins} administrateurs`,
        detail: 'Plus de 10 % des comptes ont tous les droits : réserve ce rôle à quelques personnes.' });
    } else {
      resultat.push({ niveau: 'ok', titre: `${admins} administrateurs`, detail: 'Le site ne dépend pas d\'une seule personne.' });
    }

    // 3. Organisateurs sans événement
    const inactifs = this.organisateursInactifs().length;
    resultat.push(inactifs === 0
      ? { niveau: 'ok', titre: 'Tous les organisateurs ont publié un événement', detail: 'Chaque rôle d\'organisateur est utilisé.' }
      : { niveau: 'attention', titre: `${inactifs} organisateur(s) sans événement`,
          detail: 'Le rôle donne le droit de publier : vérifie s\'il est encore utile (liste ci-dessous).' });

    // 4. Couverture des villes
    const villes = this.villesSansOrganisateur().length;
    resultat.push(villes === 0
      ? { niveau: 'ok', titre: 'Toutes les villes actives ont un organisateur', detail: 'Chaque ville d\'au moins 3 membres a un relais local.' }
      : { niveau: 'attention', titre: `${villes} ville(s) sans organisateur local`,
          detail: 'Des membres y sont nombreux mais personne ne peut y créer d\'événement.' });

    // 5. Comptes suspendus
    if (suspendus > 0) {
      resultat.push({ niveau: 'attention', titre: `${suspendus} compte(s) suspendu(s)`,
        detail: 'Pense à les réactiver ou à les supprimer une fois la situation réglée.' });
    }
    return resultat;
  });

  // Score global : part des contrôles au vert
  score = computed(() => {
    const liste = this.verifications();
    return Math.round((liste.filter((v) => v.niveau === 'ok').length * 100) / Math.max(1, liste.length));
  });

  changerRole(membre: MembreAdmin, role: Role): void {
    this.enCours.set(membre.id);
    this.erreur.set('');
    this.adminService.changerRole(membre.id, role).subscribe({
      next: () => {
        this.enCours.set(null);
        this.modifie.emit();
      },
      error: (erreur) => {
        this.enCours.set(null);
        this.erreur.set(messageErreur(erreur, 'Le rôle n\'a pas pu être modifié.'));
      },
    });
  }
}
