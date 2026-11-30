import { Component, EventEmitter, Input, Output, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActionsParcours } from '../../../composants/actions-parcours/actions-parcours';
import { Utilisateur } from '../../../modeles/utilisateur';
import { messageErreur } from '../../../outils/format';
import { UtilisateurService } from '../../../services/utilisateur.service';

@Component({
  imports: [ReactiveFormsModule, ActionsParcours],
  selector: 'app-informations-personnelles',
  styleUrl: './informations-personnelles.scss',
  templateUrl: './informations-personnelles.html',
})
export class InformationsPersonnelles {
  private fb = inject(FormBuilder);
  private utilisateurService = inject(UtilisateurService);

  @Input({ required: true }) utilisateur!: Utilisateur;
  @Output() profilModifie = new EventEmitter<Utilisateur>();

  edition = signal(false);
  enregistrement = signal(false);
  erreur = signal('');
  message = signal('');
  formulaire = this.fb.nonNullable.group({
    prenom: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(80)]],
    nom: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(80)]],
    ville: ['', Validators.maxLength(100)],
  });

  modifier(): void {
    const { prenom, nom, ville } = this.utilisateur;
    this.formulaire.reset({ prenom, nom, ville: ville ?? '' });
    this.erreur.set('');
    this.message.set('');
    this.edition.set(true);
  }

  enregistrer(): void {
    if (this.enregistrement()) return;
    if (this.formulaire.invalid) {
      this.formulaire.markAllAsTouched();
      return;
    }

    this.enregistrement.set(true);
    this.erreur.set('');
    this.utilisateurService.modifierMonProfil(this.formulaire.getRawValue()).subscribe({
      next: (profil) => {
        this.profilModifie.emit(profil);
        this.enregistrement.set(false);
        this.edition.set(false);
        this.message.set('Informations enregistrées.');
      },
      error: (erreur) => {
        this.enregistrement.set(false);
        this.erreur.set(messageErreur(erreur, 'Impossible de modifier tes informations.'));
      },
    });
  }
}
