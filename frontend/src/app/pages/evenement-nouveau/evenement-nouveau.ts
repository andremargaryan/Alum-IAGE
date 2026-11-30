import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { LienRetour } from '../../composants/lien-retour/lien-retour';
import { CATEGORIES_EVENEMENT } from '../../modeles/categories';
import { messageErreur } from '../../outils/format';
import { EvenementService } from '../../services/evenement.service';
import { SessionService } from '../../services/session.service';

// Un seul formulaire pour créer (/evenements/nouveau) et modifier (/evenements/:id/modifier) un événement.
@Component({
  selector: 'app-evenement-nouveau',
  imports: [ReactiveFormsModule, RouterLink, LienRetour],
  templateUrl: './evenement-nouveau.html',
  styleUrl: './evenement-nouveau.scss',
})
export class EvenementNouveau implements OnInit {
  private fb = inject(FormBuilder);
  private evenementService = inject(EvenementService);
  private session = inject(SessionService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  categories = CATEGORIES_EVENEMENT;

  formulaire = this.fb.nonNullable.group({
    titre: ['', [Validators.required, Validators.maxLength(200)]],
    description: ['', Validators.required],
    categorieId: [CATEGORIES_EVENEMENT[0].id, Validators.required],
    dateEvenement: ['', Validators.required],
    lieu: ['', [Validators.required, Validators.maxLength(150)]],
    adresse: ['', [Validators.required, Validators.maxLength(255)]],
    capaciteMax: [null as number | null, Validators.min(1)],
  });

  // null = création ; sinon l'identifiant de l'événement modifié
  idModifie = signal<number | null>(null);
  modeModification = computed(() => this.idModifie() !== null);
  chargement = signal(false);
  nonAutorise = signal(false);
  envoiEnCours = signal(false);
  erreur = signal('');

  ngOnInit(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    if (!id) return;

    // Modification : on remplit le formulaire avec l'événement existant (GET /api/events/{id})
    this.idModifie.set(id);
    this.chargement.set(true);
    this.evenementService.detail(id).subscribe({
      next: (evenement) => {
        const moi = this.session.utilisateur();
        // Le backend refuserait aussi (403) : on évite juste d'afficher un formulaire inutile
        this.nonAutorise.set(!moi || (moi.userId !== evenement.auteurId && moi.role !== 'ADMIN'));
        this.formulaire.setValue({
          titre: evenement.titre,
          description: evenement.description,
          categorieId: evenement.categorieId,
          dateEvenement: evenement.dateEvenement.substring(0, 16), // "2026-12-10T18:30" pour l'input datetime-local
          lieu: evenement.lieu,
          adresse: evenement.adresse,
          capaciteMax: evenement.capaciteMax,
        });
        this.chargement.set(false);
      },
      error: (erreur) => {
        this.erreur.set(messageErreur(erreur, 'Événement introuvable.'));
        this.chargement.set(false);
      },
    });
  }

  // Formulaire validé : POST /api/events (création) ou PUT /api/events/{id} (modification)
  enregistrer(): void {
    if (this.formulaire.invalid) {
      this.formulaire.markAllAsTouched();
      return;
    }
    this.envoiEnCours.set(true);
    this.erreur.set('');

    const valeurs = this.formulaire.getRawValue();
    const evenement = {
      ...valeurs,
      categorieId: Number(valeurs.categorieId),
      // L'input datetime-local donne "2026-12-10T18:30" : Spring attend les secondes.
      dateEvenement: valeurs.dateEvenement.length === 16 ? valeurs.dateEvenement + ':00' : valeurs.dateEvenement,
      capaciteMax: valeurs.capaciteMax ? Number(valeurs.capaciteMax) : null,
    };

    const id = this.idModifie();
    const requete = id === null ? this.evenementService.creer(evenement) : this.evenementService.modifier(id, evenement);
    requete.subscribe({
      next: (enregistre) => this.router.navigate(['/evenements', enregistre.id]),
      error: (erreur) => {
        const message = id === null ? "L'événement n'a pas pu être créé." : "L'événement n'a pas pu être modifié.";
        this.erreur.set(messageErreur(erreur, message));
        this.envoiEnCours.set(false);
      },
    });
  }

  champInvalide(nom: 'titre' | 'description' | 'dateEvenement' | 'lieu' | 'adresse' | 'capaciteMax'): boolean {
    const champ = this.formulaire.controls[nom];
    return champ.invalid && champ.touched;
  }
}
