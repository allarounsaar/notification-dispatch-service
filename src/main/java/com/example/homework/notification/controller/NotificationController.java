package com.example.homework.notification.controller;

import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.homework.notification.dto.NotificationRequest;
import com.example.homework.notification.dto.NotificationResponse;
import com.example.homework.notification.service.NotificationService;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

  private final NotificationService notificationService;

  public NotificationController(NotificationService notificationService) {
    this.notificationService = notificationService;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public NotificationResponse send(@Valid @RequestBody NotificationRequest request) {
    return notificationService.processNotification(request);
  }

  @GetMapping
  public Page<NotificationResponse> history(@ParameterObject Pageable pageable) {
    return notificationService.getHistory(pageable);
  }
}
