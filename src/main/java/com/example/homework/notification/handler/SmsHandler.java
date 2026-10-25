package com.example.homework.notification.handler;

import org.springframework.stereotype.Component;

@Component
public class SmsHandler implements NotificationHandler {
  @Override
  public String type() {
    return "SMS";
  }

  @Override
  public void execute(String target, String payload) {
    System.out.println("[SMS] " + target + " -> " + payload);
  }
}
