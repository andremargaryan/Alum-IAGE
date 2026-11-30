import { NgTemplateOutlet } from '@angular/common';
import { Component, Input, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActionsParcours } from '../../composants/actions-parcours/actions-parcours';
import { PARCOURS_MIAGE, UNIVERSITES_MIAGE } from '../../modeles/referentiel-miage';
import { Formation } from '../../modeles/utilisateur';
import { messageErreur } from '../../outils/format';
import { UtilisateurService } from '../../services/utilisateur.service';

type TypeFormation = 'MIAGE' | 'AUTRE';

@Component({
  selector: 'app-formations-profil',
  imports: [ActionsParcours, NgTemplateOutlet, ReactiveFormsModule],
  templateUrl: './formations-profil.html',
  styleUrls: ['./parcours-profil.scss', './formations-profil.scss'],
})
export class FormationsProfil implements OnInit {
  @Input({ required: true }) userId!: number;

  private fb = inject(FormBuilder);
  private utilisateurService = inject(UtilisateurService);

  formations = signal<Formation[]>([]);
  chargement = signal(true);
  erreurChargement = signal(false);
  formulaireOuvert = signal(false);
  envoiEnCours = signal(false);
  erreurAjout = signal('');
  messageFormation = signal('');
  private formationEnEdition = signal<Formation | null>(null);
  editionId = computed(() => this.formationEnEdition()?.id ?? null);
  aSupprimer = signal<number | null>(null);
  suppressionEnCours = signal(false);
  erreurSuppression = signal('');

  formationsTriees = computed(() =>
    [...this.formations()].sort((a, b) => b.anneeDebut - a.anneeDebut),
  );
  universites = computed(() => {
    const formation = this.formationEnEdition();
    if (formation && formation.etablissementId !== null
        && !UNIVERSITES_MIAGE.some((universite) => universite.id === formation.etablissementId)) {
      return [...UNIVERSITES_MIAGE, { id: formation.etablissementId, nom: formation.etablissementNom }];
    }
    return UNIVERSITES_MIAGE;
  });

  formulaire = this.fb.nonNullable.group({
    type: this.fb.nonNullable.control<TypeFormation>('MIAGE'),
    etablissementId: this.fb.control<number | null>(null, Validators.required),
    parcoursId: this.fb.control<number | null>(null),
    intituleDiplome: [{ value: '', disabled: true }, [Validators.required, Validators.pattern(/\S/), Validators.maxLength(150)]],
    etablissementLibre: [{ value: '', disabled: true }, [Validators.required, Validators.pattern(/\S/), Validators.maxLength(150)]],
    anneeDebut: this.fb.control<number | null>(null, [
      Validators.required,
      Validators.pattern(/^[1-9]\d{3}$/),
    ]),
    anneeFin: this.fb.control<number | null>(null, Validators.pattern(/^[1-9]\d{3}$/)),
    commentaire: [''],
  });

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.erreurChargement.set(false);
    this.utilisateurService.formations(this.userId).subscribe({
      next: (formations) => {
        this.formations.set(formations);
        this.chargement.set(false);
      },
      error: () => {
        this.erreurChargement.set(true);
        this.chargement.set(false);
      },
    });
  }

  parcoursProposes() {
    const universite = this.formulaire.controls.etablissementId.value;
    const parcours = PARCOURS_MIAGE.filter((proposition) => proposition.etablissementId === universite);
    const formation = this.formationEnEdition();
    if (formation && universite !== null && formation.etablissementId === universite && formation.parcoursId !== null
        && !parcours.some((proposition) => proposition.id === formation.parcoursId)) {
      parcours.push({
        id: formation.parcoursId,
        etablissementId: universite,
        nom: formation.parcoursIntitule ?? formation.parcoursCode ?? 'Spécialité enregistrée',
      });
    }
    return parcours;
  }

  changerType(type: TypeFormation): void {
    const { etablissementId, parcoursId, intituleDiplome, etablissementLibre } = this.formulaire.controls;
    this.erreurAjout.set('');
    if (type === 'MIAGE') {
      etablissementId.enable();
      parcoursId.enable();
      intituleDiplome.disable();
      etablissementLibre.disable();
    } else {
      etablissementId.disable();
      parcoursId.disable();
      intituleDiplome.enable();
      etablissementLibre.enable();
    }
  }

  ouvrirFormulaire(formation?: Formation): void {
    if (this.suppressionEnCours() || this.formulaireOuvert()) return;

    this.messageFormation.set('');
    this.aSupprimer.set(null);
    if (formation) {
      const type = formation.etablissementId === null ? 'AUTRE' : 'MIAGE';
      this.formationEnEdition.set(formation);
      this.formulaire.reset({
        type,
        etablissementId: formation.etablissementId,
        parcoursId: formation.parcoursId,
        intituleDiplome: type === 'AUTRE' ? formation.intituleDiplome : '',
        etablissementLibre: type === 'AUTRE' ? formation.etablissementNom : '',
        anneeDebut: formation.anneeDebut,
        anneeFin: formation.anneeFin,
        commentaire: formation.commentaire ?? '',
      });
      this.changerType(type);
    }
    this.formulaireOuvert.set(true);
  }

  fermerFormulaire(): void {
    this.formulaire.reset();
    this.changerType('MIAGE');
    this.formationEnEdition.set(null);
    this.formulaireOuvert.set(false);
  }

  basculerSuppression(id: number): void {
    if (this.suppressionEnCours() || this.formulaireOuvert()) return;

    this.messageFormation.set('');
    this.erreurSuppression.set('');
    this.aSupprimer.set(this.aSupprimer() === id ? null : id);
  }

  supprimerFormation(id: number): void {
    if (this.aSupprimer() !== id || this.suppressionEnCours()) return;

    this.suppressionEnCours.set(true);
    this.erreurSuppression.set('');
    this.utilisateurService.supprimerFormation(this.userId, id).subscribe({
      next: () => {
        this.formations.update((formations) => formations.filter((formation) => formation.id !== id));
        this.suppressionEnCours.set(false);
        this.aSupprimer.set(null);
        this.messageFormation.set('Formation supprimée.');
      },
      error: (erreur) => {
        this.erreurSuppression.set(messageErreur(erreur, 'Impossible de supprimer cette formation.'));
        this.suppressionEnCours.set(false);
      },
    });
  }

  enregistrerFormation(): void {
    if (this.envoiEnCours()) return;

    this.erreurAjout.set('');
    const {
      type, etablissementId, parcoursId, intituleDiplome, etablissementLibre, anneeDebut, anneeFin, commentaire,
    } = this.formulaire.getRawValue();
    if (this.formulaire.invalid || anneeDebut === null) {
      this.formulaire.markAllAsTouched();
      return;
    }
    if (anneeFin !== null && anneeFin < anneeDebut) {
      this.erreurAjout.set("L’année de fin doit être égale ou postérieure à l’année de début.");
      return;
    }

    const champsDiplome = type === 'MIAGE'
      ? { etablissementId, parcoursId }
      : { intituleDiplome: intituleDiplome.trim(), etablissementLibre: etablissementLibre.trim() };
    this.envoiEnCours.set(true);
    const id = this.editionId();
    const donnees = {
      ...champsDiplome,
      anneeDebut,
      anneeFin,
      commentaire: commentaire.trim() || null,
    };
    const requete = id === null
      ? this.utilisateurService.ajouterFormation(this.userId, donnees)
      : this.utilisateurService.modifierFormation(this.userId, id, donnees);
    requete.subscribe({
      next: (formation) => {
        this.formations.update((formations) => id === null
          ? [...formations, formation]
          : formations.map((element) => element.id === id ? formation : element));
        this.envoiEnCours.set(false);
        this.fermerFormulaire();
        this.messageFormation.set(id === null ? 'Formation ajoutée.' : 'Formation modifiée.');
      },
      error: (erreur) => {
        this.erreurAjout.set(messageErreur(erreur, 'Impossible d’enregistrer cette formation.'));
        this.envoiEnCours.set(false);
      },
    });
  }
}
