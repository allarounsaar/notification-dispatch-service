package com.example.homework.notification.handler;

import org.springframework.stereotype.Component;

@Component
public class PushHandler implements NotificationHandler {
  @Override
  public String type() {
    return "PUSH";
  }

  @Override
  public void execute(String target, String payload) {
    System.out.println("[PUSH] " + target + " -> " + payload);
  }
}
