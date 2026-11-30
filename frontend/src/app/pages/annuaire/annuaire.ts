import { Component, ElementRef, Injector, OnDestroy, OnInit, ViewChild, afterNextRender, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, ParamMap, RouterLink } from '@angular/router';
import { forkJoin, Subscription } from 'rxjs';
import { Avatar } from '../../composants/avatar/avatar';
import { Experience, Formation, Utilisateur } from '../../modeles/utilisateur';
import { initiales, messageErreur, normaliserVille, teinteAvatar } from '../../outils/format';
import { SessionService } from '../../services/session.service';
import { UtilisateurService } from '../../services/utilisateur.service';

@Component({
  selector: 'app-annuaire',
  imports: [FormsModule, Avatar, RouterLink],
  templateUrl: './annuaire.html',
  styleUrl: './annuaire.scss',
})
export class Annuaire implements OnInit, OnDestroy {
  private utilisateurService = inject(UtilisateurService);
  private session = inject(SessionService);
  estAdmin = this.session.estAdmin;
  private route = inject(ActivatedRoute);
  private injector = inject(Injector);
  private requeteProfil?: Subscription;
  private requeteMembres?: Subscription;
  private suiviAdresse?: Subscription;
  @ViewChild('ficheProfil') ficheProfil?: ElementRef<HTMLElement>;

  membres = signal<Utilisateur[]>([]);
  recherche = signal('');
  villeChoisie = signal('');
  chargement = signal(true);
  erreur = signal('');

  selection = signal<Utilisateur | null>(null);
  membreDemande = signal<number | null>(null);
  experiences = signal<Experience[]>([]);
  formations = signal<Formation[]>([]);
  chargementProfil = signal(false);

  initiales = initiales;
  teinteAvatar = teinteAvatar;

  // Les villes proposées dans le filtre, sans doublon et triées
  villes = computed(() => {
    const villes = new Map<string, string>();
    for (const membre of this.membres()) {
      const ville = membre.ville?.trim();
      if (ville) {
        const cle = normaliserVille(ville);
        if (!villes.has(cle)) villes.set(cle, ville);
      }
    }
    return [...villes.values()].sort((a, b) => a.localeCompare(b, 'fr'));
  });

  // Recherche par nom ou ville, faite dans le navigateur
  membresAffiches = computed(() => {
    const texte = this.recherche().trim().toLowerCase();
    const ville = normaliserVille(this.villeChoisie());
    return this.membres().filter((membre) => {
      const nomComplet = `${membre.prenom} ${membre.nom} ${membre.ville ?? ''}`.toLowerCase();
      return (!texte || nomComplet.includes(texte))
        && (!ville || normaliserVille(membre.ville ?? '') === ville);
    });
  });

  // L'expérience sans date de fin est le poste actuel
  posteActuel = computed(() => this.experiences().find((experience) => experience.anneeFin === null) ?? null);

  ngOnInit(): void {
    // GET /users
    this.requeteMembres = this.utilisateurService.lister().subscribe({
      next: (liste) => {
        this.membres.set(liste);
        this.chargement.set(false);
        this.suiviAdresse = this.route.queryParamMap.subscribe((parametres) => {
          this.appliquerAdresse(parametres);
        });
      },
      error: (erreur) => {
        this.erreur.set(messageErreur(erreur, "Impossible de charger l'annuaire."));
        this.chargement.set(false);
      },
    });
  }

  ngOnDestroy(): void {
    this.requeteMembres?.unsubscribe();
    this.suiviAdresse?.unsubscribe();
    this.requeteProfil?.unsubscribe();
  }

  private appliquerAdresse(parametres: ParamMap): void {
    const id = Number(parametres.get('membre'));
    const membre = this.membres().find((profil) => profil.id === id);
    const villeDemandee = normaliserVille(parametres.get('ville') ?? '');
    const ville = this.villes().find((nom) => normaliserVille(nom) === villeDemandee);

    this.membreDemande.set(membre?.id ?? null);
    this.recherche.set('');
    this.villeChoisie.set(membre ? '' : ville ?? '');
    const profil = membre ?? this.membresAffiches()[0] ?? null;
    this.choisir(profil);
    if (membre) this.faireDefilerVers(membre.id);
  }

  changerVille(ville: string): void {
    this.villeChoisie.set(ville);
    const membres = this.membresAffiches();
    if (!membres.some((membre) => membre.id === this.selection()?.id)) {
      this.choisir(membres[0] ?? null);
    }
  }

  ouvrirProfil(membre: Utilisateur): void {
    this.choisir(membre);
    if (this.petitEcran()) this.faireDefilerVers(membre.id);
  }

  // GET /api/users/{id}/experiences et /formations pour le profil sélectionné
  private choisir(membre: Utilisateur | null): void {
    // Une réponse tardive ne doit pas remplir la fiche du membre suivant.
    this.requeteProfil?.unsubscribe();
    if (membre?.id !== this.selection()?.id) this.ficheProfil?.nativeElement.scrollTo({ top: 0 });
    this.selection.set(membre);
    this.experiences.set([]);
    this.formations.set([]);
    this.chargementProfil.set(membre !== null);
    if (!membre) return;

    this.requeteProfil = forkJoin({
      experiences: this.utilisateurService.experiences(membre.id),
      formations: this.utilisateurService.formations(membre.id),
    }).subscribe({
      next: ({ experiences, formations }) => {
        this.experiences.set(experiences);
        this.formations.set(formations);
        this.chargementProfil.set(false);
      },
      error: () => {
        this.chargementProfil.set(false);
      },
    });
  }

  private petitEcran(): boolean {
    return window.matchMedia('(max-width: 1100px)').matches;
  }

  private faireDefilerVers(membreId: number): void {
    afterNextRender(() => {
      if (this.selection()?.id !== membreId) return;

      if (this.petitEcran()) {
        this.ficheProfil?.nativeElement.scrollIntoView({ block: 'start' });
      } else {
        document.getElementById('membre-' + membreId)?.scrollIntoView({ block: 'nearest' });
      }
    }, { injector: this.injector });
  }

  estMoi(membre: Utilisateur): boolean {
    return membre.id === this.session.utilisateur()?.userId;
  }

  libelleRole(membre: Utilisateur): string {
    return membre.role === 'ORGANISATEUR' ? 'Organisateur' : membre.role === 'ADMIN' ? 'Admin' : 'Membre';
  }
}
