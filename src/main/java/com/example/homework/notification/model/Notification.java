package com.example.homework.notification.model;

import java.time.Instant;

public record Notification(
    long id,
    NotificationChannel channel,
    String target,
    String payload,
    NotificationStatus status,
    int failureCount,
    int dispatchCount,
    boolean blocked,
    String message,
    Instant createdAt,
    Instant updatedAt) {
}
