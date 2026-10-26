package com.example.homework.notification.config;

import java.time.Duration;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "notification")
public record NotificationProperties(
    @Positive
    int rateLimitMaxRequests,
    @NotNull
    Duration rateLimitWindow,
    @Positive
    int circuitBreakerFailureThreshold,
    @NotNull
    Duration circuitBreakerOpenDuration) {
}
