package com.example.homework.notification.dto;

import java.time.Instant;

import com.example.homework.notification.model.Notification;
import com.example.homework.notification.model.NotificationChannel;
import com.example.homework.notification.model.NotificationStatus;

public record NotificationResponse(
    long id,
    NotificationChannel channel,
    String target,
    String payload,
    NotificationStatus status,
    int failureCount,
    int dispatchCount,
    String blocked,
    String message,
    Instant createdAt,
    Instant updatedAt) {

  public static NotificationResponse from(Notification notification) {
    if (notification == null) {
      return null;
    }
    return new NotificationResponse(
        notification.id(),
        notification.channel(),
        notification.target(),
        notification.payload(),
        notification.status(),
        notification.failureCount(),
        notification.dispatchCount(),
        notification.blocked() ? "Y" : "N",
        notification.message(),
        notification.createdAt(),
        notification.updatedAt());
  }
}
