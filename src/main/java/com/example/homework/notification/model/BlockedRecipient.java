package com.example.homework.notification.model;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.Id;

public record BlockedRecipient(
    @Id UUID id,
    String target,
    String reason,
    Instant createdAt) {

  public static BlockedRecipient create(String target, String reason, Instant now) {
    return new BlockedRecipient(null, target, reason, now);
  }
}
