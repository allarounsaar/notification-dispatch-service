package com.example.homework.notification.dto;

import com.example.homework.notification.model.NotificationChannel;

public class LegacyNotificationRequest {

  private NotificationChannel channel;
  private String target;
  private String payload;

  public NotificationChannel getChannel() {
    return channel;
  }

  public void setChannel(NotificationChannel channel) {
    this.channel = channel;
  }

  public String getTarget() {
    return target;
  }

  public void setTarget(String target) {
    this.target = target;
  }

  public String getPayload() {
    return payload;
  }

  public void setPayload(String payload) {
    this.payload = payload;
  }
}
