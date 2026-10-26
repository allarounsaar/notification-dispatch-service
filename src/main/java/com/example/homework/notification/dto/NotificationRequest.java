package com.example.homework.notification.dto;

import com.example.homework.notification.model.NotificationChannel;

public record NotificationRequest(NotificationChannel channel, String target, String payload) {
}
