package com.example.homework.notification.handler;

import org.springframework.stereotype.Component;

import com.example.homework.notification.model.NotificationChannel;

@Component
public class EmailHandler implements NotificationHandler {
  @Override
  public NotificationChannel channel() {
    return NotificationChannel.EMAIL;
  }

  @Override
  public void execute(String target, String payload) throws Exception {
    if (target != null && target.contains("error")) {
      throw new RuntimeException("SMTP Timeout");
    }
    System.out.println("[EMAIL] " + target + " -> " + payload);
  }
}
