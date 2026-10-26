package com.example.homework.notification.model;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.Id;

public record Notification(
    @Id UUID id,
    NotificationChannel channel,
    String target,
    String payload,
    NotificationStatus status,
    String message,
    Instant createdAt,
    Instant updatedAt) {

  private static final int MESSAGE_MAX_LENGTH = 255;

  public static Notification create(NotificationChannel channel, String target, String payload) {
    Instant now = Instant.now();
    return new Notification(null, channel, target, payload, NotificationStatus.NEW, "START", now, now);
  }

  public Notification withStatus(NotificationStatus newStatus, String newMessage) {
    return new Notification(id, channel, target, payload, newStatus, shorten(newMessage), createdAt, Instant.now());
  }

  private static String shorten(String value) {
    return value == null || value.length() <= MESSAGE_MAX_LENGTH ? value : value.substring(0, MESSAGE_MAX_LENGTH);
  }
}
