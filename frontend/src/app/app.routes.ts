import { Routes } from '@angular/router';
import { EspaceMembre } from './composants/espace-membre/espace-membre';
import { adminGuard, connecteGuard, inviteGuard } from './gardes/connecte.guard';
import { Accueil } from './pages/accueil/accueil';
import { Annuaire } from './pages/annuaire/annuaire';
import { Connexion } from './pages/connexion/connexion';
import { EvenementDetail } from './pages/evenement-detail/evenement-detail';
import { EvenementNouveau } from './pages/evenement-nouveau/evenement-nouveau';
import { Evenements } from './pages/evenements/evenements';
import { ForumDetail } from './pages/forum-detail/forum-detail';
import { ForumNouveau } from './pages/forum-nouveau/forum-nouveau';
import { Forum } from './pages/forum/forum';
import { Inscription } from './pages/inscription/inscription';
import { Profil } from './pages/profil/profil';
import { TableauDeBord } from './pages/tableau-de-bord/tableau-de-bord';

export const routes: Routes = [
  // Pages publiques : si on est déjà connecté, on part au tableau de bord.
  { path: '', component: Accueil, canActivate: [inviteGuard] },
  { path: 'connexion', component: Connexion, canActivate: [inviteGuard] },
  { path: 'inscription', component: Inscription, canActivate: [inviteGuard] },

  // Espace membre : barre latérale + barre du haut, et la page choisie au centre.
  {
    path: '',
    component: EspaceMembre,
    canActivate: [connecteGuard],
    children: [
      { path: 'tableau-de-bord', component: TableauDeBord, data: { titre: 'Tableau de bord' } },
      { path: 'evenements', component: Evenements, data: { titre: 'Espace événements' } },
      { path: 'evenements/nouveau', component: EvenementNouveau, data: { titre: 'Créer un événement' } },
      { path: 'evenements/:id', component: EvenementDetail, data: { titre: 'Événement' } },
      { path: 'evenements/:id/modifier', component: EvenementNouveau, data: { titre: 'Modifier un événement' } },
      { path: 'annuaire', component: Annuaire, data: { titre: 'Annuaire des alumni' } },
      { path: 'profil', component: Profil, data: { titre: 'Mon profil' } },
      { path: 'forum', component: Forum, data: { titre: 'Forum & discussions' } },
      { path: 'forum/nouveau', component: ForumNouveau, data: { titre: 'Nouveau post' } },
      { path: 'forum/:id', component: ForumDetail, data: { titre: 'Discussion' } },
      // Chargée à la demande : seuls les administrateurs téléchargent le code de l'espace admin
      {
        path: 'admin',
        loadComponent: () => import('./pages/admin/admin').then((m) => m.Admin),
        canActivate: [adminGuard],
        data: { titre: 'Administration' },
      },
    ],
  },

  // Route de repli : toute adresse inconnue renvoie vers l'accueil.
  { path: '**', redirectTo: '' },
];
