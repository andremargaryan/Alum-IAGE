package com.example.backend;

import com.example.backend.dto.NotificationResponseDto;
import com.example.backend.dto.request.CommentaireCreateDto;
import com.example.backend.entity.Categorie;
import com.example.backend.entity.LiaisonNotification;
import com.example.backend.entity.Notification;
import com.example.backend.entity.Post;
import com.example.backend.entity.PostEvenement;
import com.example.backend.entity.PostFavori;
import com.example.backend.entity.PostForum;
import com.example.backend.entity.StatutUser;
import com.example.backend.entity.TypePost;
import com.example.backend.entity.User;
import com.example.backend.repository.CommentaireRepository;
import com.example.backend.repository.LiaisonNotificationRepository;
import com.example.backend.repository.NotificationRepository;
import com.example.backend.repository.PostFavoriRepository;
import com.example.backend.repository.PostRepository;
import com.example.backend.repository.UserRepository;
import com.example.backend.service.CommentaireService;
import com.example.backend.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class NotificationsForumTest {

    private final User auteur = membre(1);
    private final User lecteur = membre(2);
    private final PostForum sujet = new PostForum();
    private final CommentaireRepository commentaires = mock(CommentaireRepository.class);
    private final PostRepository posts = mock(PostRepository.class);
    private final UserRepository utilisateurs = mock(UserRepository.class);
    private final NotificationRepository notifications = mock(NotificationRepository.class);
    private final LiaisonNotificationRepository liaisons = mock(LiaisonNotificationRepository.class);
    private final PostFavoriRepository favoris = mock(PostFavoriRepository.class);
    private final CommentaireService service = new CommentaireService(commentaires, posts, utilisateurs,
            new NotificationService(notifications, liaisons, favoris, utilisateurs));

    @BeforeEach
    void preparer() {
        Categorie categorie = new Categorie();
        categorie.setTypePost(TypePost.FORUM);
        sujet.setId(3);
        sujet.setCategorie(categorie);
        sujet.setTitre("Bienvenue dans la discussion");
        sujet.setUser(auteur);
        when(posts.findById(3)).thenReturn(Optional.of(sujet));
        when(utilisateurs.findById(1)).thenReturn(Optional.of(auteur));
        when(utilisateurs.findById(2)).thenReturn(Optional.of(lecteur));
        when(commentaires.save(any())).thenAnswer(requete -> requete.getArgument(0));
    }

    @Test
    void uneReponseNotifieUneSeuleFoisLeDestinataireQuiAAccepte() {
        when(favoris.findByPostIdWithUser(3)).thenReturn(List.of(
                new PostFavori(auteur, sujet), new PostFavori(lecteur, sujet)));
        when(notifications.save(any())).thenAnswer(requete -> requete.getArgument(0));

        service.ajouterCommentaire(2, 3, reponse());

        ArgumentCaptor<Iterable<LiaisonNotification>> destinataires = ArgumentCaptor.captor();
        verify(liaisons).saveAll(destinataires.capture());
        assertThat(destinataires.getValue()).singleElement().satisfies(liaison -> {
            assertThat(liaison.getUser()).isEqualTo(auteur);
            assertThat(liaison.isRead()).isFalse();
            NotificationResponseDto dto = NotificationResponseDto.from(liaison);
            assertThat(dto.postId()).isEqualTo(3);
            assertThat(dto.typePost()).isEqualTo(TypePost.FORUM);
        });
    }

    @Test
    void unePreferenceDesactiveeEmpecheUneNouvelleNotification() {
        auteur.setNotificationsActives(false);

        service.ajouterCommentaire(2, 3, reponse());

        verifyNoInteractions(notifications, liaisons);
    }

    @Test
    void leMembreNeRecoitPasDalertePourSaPropreReponse() {
        service.ajouterCommentaire(1, 3, reponse());

        verifyNoInteractions(notifications, liaisons);
    }

    @Test
    void uneNotificationDEvenementGardeSonTypePourLaNavigation() {
        Post evenement = new PostEvenement();
        Categorie categorie = new Categorie();
        categorie.setTypePost(TypePost.EVENEMENT);
        evenement.setCategorie(categorie);
        Notification notification = new Notification();
        notification.setPost(evenement);

        assertThat(NotificationResponseDto.from(new LiaisonNotification(notification, auteur, false)).typePost())
                .isEqualTo(TypePost.EVENEMENT);
    }

    private static CommentaireCreateDto reponse() {
        CommentaireCreateDto dto = new CommentaireCreateDto();
        dto.setTexte("Merci pour les informations !");
        return dto;
    }

    private static User membre(int id) {
        User user = new User();
        user.setId(id);
        user.setPrenom("Camille");
        user.setNom("Martin");
        user.setStatut(StatutUser.ACTIF);
        return user;
    }
}
