package com.example.homework.notification.handler;

public interface NotificationHandler {
  String type();

  void execute(String target, String payload) throws Exception;
}
