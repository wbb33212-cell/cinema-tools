package com.cinema.notification.dto;

import com.cinema.notification.entity.Notification;

import java.time.LocalDateTime;

public record NotificationView(long id, String type, String title, String content, boolean read,
                               LocalDateTime createdAt) {

    public static NotificationView of(Notification notification) {
        return new NotificationView(notification.getId(), notification.getType(), notification.getTitle(),
                notification.getContent(), notification.getReadFlag() != null && notification.getReadFlag() == 1,
                notification.getCreatedAt());
    }
}
