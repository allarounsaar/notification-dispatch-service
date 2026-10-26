package com.example.homework.notification.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
    return notificationService.processNotification(request.channel(), request.target(), request.payload());
  }

  @GetMapping
  public List<NotificationResponse> history() {
    return notificationService.getHistory();
  }

  @GetMapping("/latest")
  public ResponseEntity<NotificationResponse> latest() {
    return ResponseEntity.ofNullable(notificationService.getLatestState());
  }
}
