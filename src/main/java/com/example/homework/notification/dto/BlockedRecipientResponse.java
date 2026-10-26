package com.example.homework.notification.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.homework.notification.model.BlockedRecipient;

public record BlockedRecipientResponse(
    UUID id,
    String target,
    String reason,
    Instant createdAt) {

  public static BlockedRecipientResponse from(BlockedRecipient blockedRecipient) {
    return new BlockedRecipientResponse(
        blockedRecipient.id(),
        blockedRecipient.target(),
        blockedRecipient.reason(),
        blockedRecipient.createdAt());
  }
}
