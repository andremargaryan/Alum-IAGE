import { Component, Input } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  imports: [RouterLink],
  selector: 'app-lien-retour',
  styleUrl: './lien-retour.scss',
  templateUrl: './lien-retour.html',
})
export class LienRetour {
  @Input({ required: true }) destination!: string | (string | number | null)[];
}
