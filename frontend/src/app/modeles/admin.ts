import { Role } from './session';

// GET /api/admin/membres (MembreAdminDto)
export interface MembreAdmin {
  id: number;
  prenom: string;
  nom: string;
  email: string;
  ville: string | null;
  role: Role;
  statut: 'ACTIF' | 'SUSPENDU';
  createdAt: string;
  evenementsOrganises: number;
  sujetsPublies: number;
  commentaires: number;
  inscriptions: number;
}

export interface Classement {
  postId: number;
  titre: string;
  valeur: number;
}

// GET /api/admin/statistiques (StatistiquesDto)
export interface Statistiques {
  membres: {
    actifs: number;
    suspendus: number;
    supprimes: number;
    nouveauxCeMois: number;
    parRole: Record<string, number>;
    parVille: Record<string, number>;
  };
  evenements: {
    aVenir: number;
    passes: number;
    annules: number;
    parCategorie: Record<string, number>;
    inscriptions: number;
    enAttente: number;
    tauxRemplissageMoyen: number | null;
    plusPopulaires: Classement[];
  };
  forum: {
    sujets: number;
    archives: number;
    parCategorie: Record<string, number>;
    likes: number;
    commentaires: number;
    plusAimes: Classement[];
  };
}

export type VueJournal = 'ACTIVITE' | 'ACTIONS' | 'REQUETES' | 'ERREURS';

export interface PageJournal {
  lignes: LigneAudit[];
  prochainCurseur: number | null;
}

// GET /api/audit (AuditResponseDto)
export interface LigneAudit {
  id: number;
  dateAction: string;
  userId: number | null;
  action: string;
  methode: string | null;
  route: string | null;
  statutHttp: number | null;
  details: string | null;
}
