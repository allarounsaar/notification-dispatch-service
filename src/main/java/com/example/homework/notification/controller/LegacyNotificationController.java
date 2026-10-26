package com.example.homework.notification.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import com.example.homework.notification.dto.NotificationRequest;
import com.example.homework.notification.dto.NotificationResponse;
import com.example.homework.notification.service.NotificationService;

@Controller
@RequestMapping("/api/legacy/notifications")
public class LegacyNotificationController {

  private final NotificationService notificationService;

  public LegacyNotificationController(NotificationService notificationService) {
    this.notificationService = notificationService;
  }

  @RequestMapping(value = "/send", method = RequestMethod.POST)
  @ResponseBody
  public NotificationResponse send(@RequestBody NotificationRequest request) throws Exception {
    return notificationService.processNotification(request.channel(), request.target(), request.payload());
  }

  @RequestMapping(value = "/history", method = RequestMethod.GET)
  @ResponseBody
  public List<NotificationResponse> history() {
    return notificationService.getHistory();
  }

  @RequestMapping(value = "/latest", method = RequestMethod.GET)
  @ResponseBody
  public NotificationResponse latest() {
    return notificationService.getLatestState();
  }
}