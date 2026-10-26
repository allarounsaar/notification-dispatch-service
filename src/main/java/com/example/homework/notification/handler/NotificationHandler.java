package com.example.homework.notification.handler;

import com.example.homework.notification.model.NotificationChannel;

public interface NotificationHandler {
  NotificationChannel channel();

  void execute(String target, String payload) throws Exception;
}
