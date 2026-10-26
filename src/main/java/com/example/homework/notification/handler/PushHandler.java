package com.example.homework.notification.handler;

import org.springframework.stereotype.Component;

import com.example.homework.notification.model.NotificationChannel;

@Component
public class PushHandler implements NotificationHandler {
  @Override
  public NotificationChannel channel() {
    return NotificationChannel.PUSH;
  }

  @Override
  public void execute(String target, String payload) {
    System.out.println("[PUSH] " + target + " -> " + payload);
  }
}
