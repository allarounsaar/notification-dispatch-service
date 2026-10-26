package com.example.homework.notification.model;

import java.time.Instant;

public record Notification(
    long id,
    String type,
    String target,
    String payload,
    String status,
    int failureCount,
    int dispatchCount,
    boolean blocked,
    String message,
    Instant createdAt,
    Instant updatedAt) {
}
