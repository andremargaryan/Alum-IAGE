import { DatePipe } from '@angular/common';
import { Component, EventEmitter, Input, OnChanges, OnDestroy, Output, SimpleChanges, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { Avatar } from '../../composants/avatar/avatar';
import { LienProfil } from '../../composants/lien-profil/lien-profil';
import { MembreAdmin } from '../../modeles/admin';
import { Role } from '../../modeles/session';
import { initiales, messageErreur, teinteAvatar } from '../../outils/format';
import { AdminService } from '../../services/admin.service';
import { SessionService } from '../../services/session.service';

// Onglet "Membres" : chercher un compte, changer son rôle, le suspendre ou le supprimer.
@Component({
  selector: 'app-admin-membres',
  imports: [FormsModule, DatePipe, Avatar, LienProfil],
  templateUrl: './admin-membres.html',
  styleUrl: './admin-membres.scss',
})
export class AdminMembres implements OnChanges, OnDestroy {
  private adminService = inject(AdminService);
  private session = inject(SessionService);
  private defilement?: ReturnType<typeof setTimeout>;

  // La liste vient du parent ; on la range dans un signal pour que les filtres se recalculent.
  @Input({ required: true }) set membres(liste: MembreAdmin[]) {
    this.tous.set(liste);
  }
  @Input() membreCible: number | null = null;
  @Output() modifie = new EventEmitter<void>();

  tous = signal<MembreAdmin[]>([]);
  recherche = signal('');
  filtreRole = signal<Role | ''>('');
  filtreStatut = signal<'ACTIF' | 'SUSPENDU' | ''>('');

  enCours = signal<number | null>(null);           // membre en cours de modification
  aSupprimer = signal<number | null>(null);        // membre dont on attend la confirmation de suppression
  erreur = signal('');
  message = signal('');

  initiales = initiales;
  teinteAvatar = teinteAvatar;
  roles: { valeur: Role; libelle: string }[] = [
    { valeur: 'ETUDIANT', libelle: 'Étudiant' },
    { valeur: 'ORGANISATEUR', libelle: 'Organisateur' },
    { valeur: 'ADMIN', libelle: 'Admin' },
  ];

  membresAffiches = computed(() => {
    const texte = this.recherche().trim().toLowerCase();
    return this.tous().filter((m) => {
      const contenu = `${m.prenom} ${m.nom} ${m.email} ${m.ville ?? ''}`.toLowerCase();
      return (!texte || contenu.includes(texte))
        && (!this.filtreRole() || m.role === this.filtreRole())
        && (!this.filtreStatut() || m.statut === this.filtreStatut());
    });
  });

  ngOnChanges(changements: SimpleChanges): void {
    if (!changements['membreCible']) return;
    clearTimeout(this.defilement);
    if (this.membreCible === null) return;

    this.recherche.set('');
    this.filtreRole.set('');
    this.filtreStatut.set('');
    // La ligne est disponible après l’affichage de la liste.
    this.defilement = setTimeout(() => {
      const ligne = document.getElementById(`admin-membre-${this.membreCible}`);
      ligne?.scrollIntoView({ block: 'center' });
      ligne?.focus({ preventScroll: true });
    });
  }

  ngOnDestroy(): void {
    clearTimeout(this.defilement);
  }

  membreCibleIntrouvable(): boolean {
    return this.membreCible !== null && !this.tous().some((membre) => membre.id === this.membreCible);
  }

  estMoi(membre: MembreAdmin): boolean {
    return membre.id === this.session.utilisateur()?.userId;
  }

  libelleRole(role: Role): string {
    return this.roles.find((r) => r.valeur === role)?.libelle ?? role;
  }

  changerRole(membre: MembreAdmin, role: Role): void {
    this.executer(membre, this.adminService.changerRole(membre.id, role),
      `${membre.prenom} ${membre.nom} est maintenant ${this.libelleRole(role).toLowerCase()}.`);
  }

  basculerSuspension(membre: MembreAdmin): void {
    const statut = membre.statut === 'ACTIF' ? 'SUSPENDU' : 'ACTIF';
    this.executer(membre, this.adminService.changerStatut(membre.id, statut),
      statut === 'SUSPENDU' ? `${membre.prenom} ${membre.nom} est suspendu(e).` : `${membre.prenom} ${membre.nom} est réactivé(e).`);
  }

  // Deux clics : le premier demande confirmation, le second supprime
  supprimer(membre: MembreAdmin): void {
    if (this.aSupprimer() !== membre.id) {
      this.aSupprimer.set(membre.id);
      return;
    }
    this.executer(membre, this.adminService.supprimer(membre.id), `Le compte de ${membre.prenom} ${membre.nom} a été supprimé.`);
  }

  // Même déroulé pour toutes les actions : on bloque la ligne, on appelle l'API, on recharge la liste.
  private executer(membre: MembreAdmin, requete: Observable<void>, succes: string): void {
    this.enCours.set(membre.id);
    this.erreur.set('');
    this.message.set('');
    requete.subscribe({
      next: () => {
        this.enCours.set(null);
        this.aSupprimer.set(null);
        this.message.set(succes);
        this.modifie.emit();
      },
      error: (erreur) => {
        this.enCours.set(null);
        this.aSupprimer.set(null);
        this.erreur.set(messageErreur(erreur, "L'action n'a pas pu aboutir."));
        this.modifie.emit(); // la liste affichée doit refléter l'état réel (le select a pu changer)
      },
    });
  }
}
