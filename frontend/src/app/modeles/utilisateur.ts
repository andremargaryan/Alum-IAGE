import { Role } from './session';

// GET /users et GET /users/{id} (UserResponseDto)
export interface Utilisateur {
  id: number;
  prenom: string;
  nom: string;
  email: string;
  ville: string | null;
  role: Role;
  statut: 'ACTIF' | 'SUSPENDU' | 'SUPPRIME';
  createdAt: string;
}

export interface InformationsProfil {
  prenom: string;
  nom: string;
  ville: string;
}

export interface ApercuProfil {
  prenom: string;
  nom: string;
  ville: string | null;
  detail: string | null;
}

// POST /users (UserRegistrationDto)
export interface NouvelUtilisateur {
  prenom: string;
  nom: string;
  email: string;
  motDePasse: string;
  ville: string | null;
}

// POST /api/users/{id}/experiences
export interface NouvelleExperience {
  entreprise: string;
  poste: string;
  anneeDebut: number;
  anneeFin: number | null;
  commentaire: string | null;
}

export interface Experience extends NouvelleExperience {
  id: number;
}

export interface NouvelleFormation {
  etablissementId?: number | null;
  parcoursId?: number | null;
  intituleDiplome?: string;
  etablissementLibre?: string;
  anneeDebut: number;
  anneeFin: number | null;
  commentaire: string | null;
}

export interface Formation {
  id: number;
  etablissementId: number | null;
  etablissementNom: string;
  intituleDiplome: string;
  parcoursId: number | null;
  parcoursCode: string | null;
  parcoursIntitule: string | null;
  anneeDebut: number;
  anneeFin: number | null;
  commentaire: string | null;
}
