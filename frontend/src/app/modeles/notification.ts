// GET /users/{id}/notifications
export interface Notification {
  notifId: number;
  titre: string;
  message: string;
  postId: number | null;
  typePost: 'FORUM' | 'EVENEMENT' | null;
  createdAt: string;
  isRead: boolean;
}

export interface PreferencesNotifications {
  notificationsActives: boolean;
}
