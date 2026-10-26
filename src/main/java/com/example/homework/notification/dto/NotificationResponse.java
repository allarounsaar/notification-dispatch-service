package com.example.homework.notification.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.homework.notification.model.Notification;
import com.example.homework.notification.model.NotificationChannel;
import com.example.homework.notification.model.NotificationStatus;

public record NotificationResponse(
    UUID id,
    NotificationChannel channel,
    String target,
    String payload,
    NotificationStatus status,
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
        notification.message(),
        notification.createdAt(),
        notification.updatedAt());
  }
}
