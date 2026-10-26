package com.example.homework.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.example.homework.notification.model.NotificationChannel;

public record NotificationRequest(
    @NotNull NotificationChannel channel,
    @NotBlank @Size(max = 255) String target,
    @NotBlank @Size(max = 10_000) String payload) {
}
