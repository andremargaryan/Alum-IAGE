import { NgTemplateOutlet } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ActionsParcours } from '../../composants/actions-parcours/actions-parcours';
import { Avatar } from '../../composants/avatar/avatar';
import { Experience, Utilisateur } from '../../modeles/utilisateur';
import { initiales, messageErreur, teinteAvatar } from '../../outils/format';
import { NotificationService } from '../../services/notification.service';
import { SessionService } from '../../services/session.service';
import { UtilisateurService } from '../../services/utilisateur.service';
import { FormationsProfil } from './formations-profil';
import { InformationsPersonnelles } from './informations-personnelles/informations-personnelles';

@Component({
  selector: 'app-profil',
  imports: [ActionsParcours, Avatar, NgTemplateOutlet, ReactiveFormsModule, RouterLink, FormationsProfil, InformationsPersonnelles],
  templateUrl: './profil.html',
  styleUrls: ['./profil.scss', './parcours-profil.scss'],
})
export class Profil implements OnInit {
  private fb = inject(FormBuilder);
  private session = inject(SessionService);
  private utilisateurService = inject(UtilisateurService);
  private notificationService = inject(NotificationService);

  profil = signal<Utilisateur | null>(null);
  erreur = signal(false);
  experiences = signal<Experience[]>([]);
  chargementExperiences = signal(true);
  erreurExperiences = signal(false);
  formulaireOuvert = signal(false);
  envoiEnCours = signal(false);
  erreurAjout = signal('');
  messageExperience = signal('');
  editionId = signal<number | null>(null);
  aSupprimer = signal<number | null>(null);
  suppressionEnCours = signal(false);
  erreurSuppression = signal('');
  notificationsActives = signal<boolean | null>(null);
  preferencesEnCours = signal(false);
  erreurPreferences = signal('');

  experiencesTriees = computed(() =>
    [...this.experiences()].sort((a, b) => b.anneeDebut - a.anneeDebut),
  );
  posteActuel = computed(() =>
    this.experiencesTriees().find((experience) => experience.anneeFin === null),
  );

  formulaire = this.fb.nonNullable.group({
    poste: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(150)]],
    entreprise: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(150)]],
    anneeDebut: this.fb.control<number | null>(null, [
      Validators.required,
      Validators.pattern(/^[1-9]\d{3}$/),
    ]),
    anneeFin: this.fb.control<number | null>(null, Validators.pattern(/^[1-9]\d{3}$/)),
    commentaire: [''],
  });

  initiales = initiales;
  teinteAvatar = teinteAvatar;

  ngOnInit(): void {
    const utilisateur = this.session.utilisateur();
    if (!utilisateur) {
      this.erreur.set(true);
      return;
    }

    this.utilisateurService.consulter(utilisateur.userId).subscribe({
      next: (profil) => this.profil.set(profil),
      error: () => this.erreur.set(true),
    });
    this.chargerExperiences(utilisateur.userId);
    this.chargerPreferences();
  }

  actualiserProfil(profil: Utilisateur): void {
    this.profil.set(profil);
    const session = this.session.utilisateur();
    if (session?.userId === profil.id) {
      const { prenom, nom, ville } = profil;
      this.session.actualiser({ ...session, prenom, nom, ville });
    }
  }

  chargerPreferences(): void {
    this.preferencesEnCours.set(true);
    this.erreurPreferences.set('');
    this.notificationService.preferences().subscribe({
      next: (preferences) => {
        this.notificationsActives.set(preferences.notificationsActives);
        this.preferencesEnCours.set(false);
      },
      error: (erreur) => {
        this.erreurPreferences.set(messageErreur(erreur, 'Impossible de charger les préférences.'));
        this.preferencesEnCours.set(false);
      },
    });
  }

  basculerNotifications(): void {
    const actives = this.notificationsActives();
    if (actives === null || this.preferencesEnCours()) return;

    this.preferencesEnCours.set(true);
    this.erreurPreferences.set('');
    this.notificationService.modifierPreferences(!actives).subscribe({
      next: (preferences) => {
        this.notificationsActives.set(preferences.notificationsActives);
        this.preferencesEnCours.set(false);
      },
      error: (erreur) => {
        this.erreurPreferences.set(messageErreur(erreur, 'Impossible de modifier les préférences.'));
        this.preferencesEnCours.set(false);
      },
    });
  }

  chargerExperiences(userId: number): void {
    this.chargementExperiences.set(true);
    this.erreurExperiences.set(false);
    this.utilisateurService.experiences(userId).subscribe({
      next: (experiences) => {
        this.experiences.set(experiences);
        this.chargementExperiences.set(false);
      },
      error: () => {
        this.erreurExperiences.set(true);
        this.chargementExperiences.set(false);
      },
    });
  }

  ouvrirFormulaire(experience?: Experience): void {
    if (this.suppressionEnCours() || this.formulaireOuvert()) return;

    this.messageExperience.set('');
    this.aSupprimer.set(null);
    if (experience) {
      this.editionId.set(experience.id);
      this.formulaire.reset({
        poste: experience.poste,
        entreprise: experience.entreprise,
        anneeDebut: experience.anneeDebut,
        anneeFin: experience.anneeFin,
        commentaire: experience.commentaire ?? '',
      });
    }
    this.formulaireOuvert.set(true);
  }

  fermerFormulaire(): void {
    this.formulaire.reset();
    this.erreurAjout.set('');
    this.editionId.set(null);
    this.formulaireOuvert.set(false);
  }

  basculerSuppression(id: number): void {
    if (this.suppressionEnCours() || this.formulaireOuvert()) return;

    this.messageExperience.set('');
    this.erreurSuppression.set('');
    this.aSupprimer.set(this.aSupprimer() === id ? null : id);
  }

  supprimerExperience(id: number): void {
    const utilisateur = this.session.utilisateur();
    if (!utilisateur || this.aSupprimer() !== id || this.suppressionEnCours()) return;

    this.suppressionEnCours.set(true);
    this.erreurSuppression.set('');
    this.utilisateurService.supprimerExperience(utilisateur.userId, id).subscribe({
      next: () => {
        this.experiences.update((experiences) => experiences.filter((experience) => experience.id !== id));
        this.suppressionEnCours.set(false);
        this.aSupprimer.set(null);
        this.messageExperience.set('Expérience supprimée.');
      },
      error: (erreur) => {
        this.erreurSuppression.set(messageErreur(erreur, 'Impossible de supprimer cette expérience.'));
        this.suppressionEnCours.set(false);
      },
    });
  }

  champInvalide(nom: 'poste' | 'entreprise' | 'anneeDebut' | 'anneeFin'): boolean {
    const champ = this.formulaire.controls[nom];
    return champ.touched && champ.invalid;
  }

  enregistrerExperience(): void {
    const utilisateur = this.session.utilisateur();
    if (!utilisateur || this.envoiEnCours()) return;

    this.erreurAjout.set('');
    const { poste, entreprise, anneeDebut, anneeFin, commentaire } = this.formulaire.getRawValue();
    if (this.formulaire.invalid || anneeDebut === null) {
      this.formulaire.markAllAsTouched();
      return;
    }
    if (anneeFin !== null && anneeFin < anneeDebut) {
      this.erreurAjout.set("L’année de fin doit être égale ou postérieure à l’année de début.");
      return;
    }

    this.envoiEnCours.set(true);
    const id = this.editionId();
    const donnees = {
      poste: poste.trim(),
      entreprise: entreprise.trim(),
      anneeDebut,
      anneeFin,
      commentaire: commentaire.trim() || null,
    };
    const requete = id === null
      ? this.utilisateurService.ajouterExperience(utilisateur.userId, donnees)
      : this.utilisateurService.modifierExperience(utilisateur.userId, id, donnees);
    requete.subscribe({
      next: (experience) => {
        this.experiences.update((experiences) => id === null
          ? [...experiences, experience]
          : experiences.map((element) => element.id === id ? experience : element));
        this.envoiEnCours.set(false);
        this.fermerFormulaire();
        this.messageExperience.set(id === null ? 'Expérience ajoutée.' : 'Expérience modifiée.');
      },
      error: (erreur) => {
        this.erreurAjout.set(messageErreur(erreur, 'Impossible d’enregistrer cette expérience.'));
        this.envoiEnCours.set(false);
      },
    });
  }
}
