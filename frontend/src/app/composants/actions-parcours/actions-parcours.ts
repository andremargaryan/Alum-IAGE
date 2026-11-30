import { Component, EventEmitter, Input, Output } from '@angular/core';

@Component({
  selector: 'app-actions-parcours',
  templateUrl: './actions-parcours.html',
  styleUrl: './actions-parcours.scss',
})
export class ActionsParcours {
  @Input({ required: true }) libelle!: string;
  @Input() confirmation = false;
  @Input() desactive = false;
  @Input() suppressionEnCours = false;
  @Input() erreur = '';

  @Output() modifier = new EventEmitter<void>();
  @Output() basculerConfirmation = new EventEmitter<void>();
  @Output() supprimer = new EventEmitter<void>();
}
