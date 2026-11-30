export type Role = 'ETUDIANT' | 'ORGANISATEUR' | 'ADMIN';

// Réponse de /api/auth/login et /api/auth/refresh (AuthResponseDto côté Spring).
export interface Session {
  token: string;
  expireDansMinutes: number;
  resterConnecte?: boolean;
  userId: number;
  nom: string;
  prenom: string;
  email: string;
  role: Role;
  ville: string | null;
}
