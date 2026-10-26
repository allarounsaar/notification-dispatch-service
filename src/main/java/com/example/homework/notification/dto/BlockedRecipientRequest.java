package com.example.homework.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BlockedRecipientRequest(
    @NotBlank @Size(max = 255) String target,
    @Size(max = 255) String reason) {
}
