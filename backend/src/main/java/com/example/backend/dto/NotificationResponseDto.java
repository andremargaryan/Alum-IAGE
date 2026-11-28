package com.example.backend.dto;

import com.example.backend.entity.LiaisonNotification;
import com.example.backend.entity.Notification;
import com.example.backend.entity.Post;
import com.example.backend.entity.TypePost;

import java.time.LocalDateTime;

public record NotificationResponseDto(
    Integer notifId,
    String titre,
    String message,
    Integer postId,
    TypePost typePost,
    LocalDateTime createdAt,
    boolean isRead
) {
    public static NotificationResponseDto from(LiaisonNotification liaison) {
        Notification notification = liaison.getNotification();
        Post post = notification.getPost();
        return new NotificationResponseDto(
                notification.getId(),
                notification.getTitre(),
                notification.getMessage(),
                post != null ? post.getId() : null,
                post != null ? post.getCategorie().getTypePost() : null,
                notification.getCreatedAt(),
                liaison.isRead()
        );
    }
}
