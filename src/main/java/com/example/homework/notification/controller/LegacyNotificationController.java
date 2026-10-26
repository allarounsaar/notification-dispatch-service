package com.example.homework.notification.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import com.example.homework.notification.dto.LegacyNotificationRequest;
import com.example.homework.notification.dto.LegacyNotificationResponse;
import com.example.homework.notification.service.LegacyNotificationEngine;

@Controller
@RequestMapping("/api/legacy/notifications")
public class LegacyNotificationController {

  private final LegacyNotificationEngine engine;

  public LegacyNotificationController(LegacyNotificationEngine engine) {
    this.engine = engine;
  }

  @RequestMapping(value = "/send", method = RequestMethod.POST)
  @ResponseBody
  public LegacyNotificationResponse send(@RequestBody LegacyNotificationRequest request) throws Exception {
    return engine.processNotification(request.getChannel(), request.getTarget(), request.getPayload());
  }

  @RequestMapping(value = "/history", method = RequestMethod.GET)
  @ResponseBody
  public List<LegacyNotificationResponse> history() {
    return engine.getHistory();
  }

  @RequestMapping(value = "/latest", method = RequestMethod.GET)
  @ResponseBody
  public LegacyNotificationResponse latest() {
    return engine.getLatestState();
  }
}