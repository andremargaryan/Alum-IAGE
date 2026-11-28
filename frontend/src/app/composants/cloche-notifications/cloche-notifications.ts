import { DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { Subscription } from 'rxjs';
import { Notification } from '../../modeles/notification';
import { messageErreur } from '../../outils/format';
import { NotificationService } from '../../services/notification.service';
import { SessionService } from '../../services/session.service';

@Component({
  selector: 'app-cloche-notifications',
  imports: [DatePipe],
  templateUrl: './cloche-notifications.html',
  styleUrl: './cloche-notifications.scss',
})
export class ClocheNotifications implements OnInit {
  private notificationService = inject(NotificationService);
  private session = inject(SessionService);
  private router = inject(Router);
  private destruction = inject(DestroyRef);
  private requeteCompteur?: Subscription;
  private requeteListe?: Subscription;

  nonLues = signal(0);
  notifications = signal<Notification[]>([]);
  ouvert = signal(false);
  chargement = signal(false);
  lectureEnCours = signal(false);
  erreur = signal('');

  ngOnInit(): void {
    this.chargerCompteur();
  }

  basculer(): void {
    this.ouvert.set(!this.ouvert());
    if (this.ouvert()) {
      this.actualiser();
    }
  }

  fermer(): void {
    this.ouvert.set(false);
  }

  toutMarquerLu(): void {
    if (this.lectureEnCours()) return;
    this.lectureEnCours.set(true);
    this.erreur.set('');
    this.notificationService.toutMarquerLu(this.userId()).pipe(takeUntilDestroyed(this.destruction))
      .subscribe({
        next: () => {
          this.lectureEnCours.set(false);
          this.actualiser();
        },
        error: (erreur) => this.echecLecture(erreur),
      });
  }

  ouvrir(notification: Notification): void {
    if (this.lectureEnCours()) return;
    if (notification.isRead) {
      this.ouvrirContenu(notification);
      return;
    }

    this.lectureEnCours.set(true);
    this.erreur.set('');
    this.notificationService.marquerLu(this.userId(), notification.notifId)
      .pipe(takeUntilDestroyed(this.destruction))
      .subscribe({
        next: () => {
          this.lectureEnCours.set(false);
          this.ouvrirContenu(notification);
          this.actualiser();
        },
        error: (erreur) => this.echecLecture(erreur),
      });
  }

  actualiser(): void {
    this.erreur.set('');
    this.chargerCompteur();
    if (this.ouvert()) this.chargerListe();
  }

  private ouvrirContenu(notification: Notification): void {
    if (notification.postId === null || !notification.typePost) return;

    this.fermer();
    const page = notification.typePost === 'EVENEMENT' ? '/evenements' : '/forum';
    this.router.navigate([page, notification.postId]);
  }

  private echecLecture(erreur: unknown): void {
    this.erreur.set(messageErreur(erreur, 'Impossible de marquer la notification comme lue.'));
    this.lectureEnCours.set(false);
  }

  private chargerCompteur(): void {
    this.requeteCompteur?.unsubscribe();
    this.requeteCompteur = this.notificationService.nombreNonLues(this.userId())
      .pipe(takeUntilDestroyed(this.destruction))
      .subscribe({
        next: (nombre) => this.nonLues.set(nombre),
        error: (erreur) => this.erreur.set(messageErreur(erreur, 'Impossible de rafraîchir le compteur.')),
      });
  }

  private chargerListe(): void {
    this.requeteListe?.unsubscribe();
    this.chargement.set(true);
    this.requeteListe = this.notificationService.lister(this.userId())
      .pipe(takeUntilDestroyed(this.destruction))
      .subscribe({
        next: (liste) => {
          this.notifications.set(liste);
          this.chargement.set(false);
        },
        error: (erreur) => {
          this.erreur.set(messageErreur(erreur, 'Impossible de charger les notifications.'));
          this.chargement.set(false);
        },
      });
  }

  private userId(): number {
    return this.session.utilisateur()!.userId;
  }
}
