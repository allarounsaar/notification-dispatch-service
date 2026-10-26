package com.example.homework.notification.sender;

import com.example.homework.notification.model.NotificationChannel;

public interface NotificationSender {
  NotificationChannel channel();

  void send(String target, String payload) throws Exception;
}
