package com.example.homework.notification.dto;

import java.sql.Timestamp;

import com.example.homework.notification.model.Notification;
import com.example.homework.notification.model.NotificationChannel;
import com.example.homework.notification.model.NotificationStatus;

public class LegacyNotificationResponse {

  private long id;
  private NotificationChannel channel;
  private String target;
  private String payload;
  private NotificationStatus status;
  private int failureCount;
  private int dispatchCount;
  private String blocked;
  private String message;
  private Timestamp createdAt;
  private Timestamp updatedAt;

  public static LegacyNotificationResponse from(Notification notification) {
    if (notification == null) {
      return null;
    }

    LegacyNotificationResponse response = new LegacyNotificationResponse();
    response.setId(notification.id());
    response.setChannel(notification.channel());
    response.setTarget(notification.target());
    response.setPayload(notification.payload());
    response.setStatus(notification.status());
    response.setFailureCount(notification.failureCount());
    response.setDispatchCount(notification.dispatchCount());
    response.setBlocked(notification.blocked() ? "Y" : "N");
    response.setMessage(notification.message());
    response.setCreatedAt(Timestamp.from(notification.createdAt()));
    response.setUpdatedAt(Timestamp.from(notification.updatedAt()));
    return response;
  }

  public long getId() {
    return id;
  }

  public void setId(long id) {
    this.id = id;
  }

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

  public NotificationStatus getStatus() {
    return status;
  }

  public void setStatus(NotificationStatus status) {
    this.status = status;
  }

  public int getFailureCount() {
    return failureCount;
  }

  public void setFailureCount(int failureCount) {
    this.failureCount = failureCount;
  }

  public int getDispatchCount() {
    return dispatchCount;
  }

  public void setDispatchCount(int dispatchCount) {
    this.dispatchCount = dispatchCount;
  }

  public String getBlocked() {
    return blocked;
  }

  public void setBlocked(String blocked) {
    this.blocked = blocked;
  }

  public String getMessage() {
    return message;
  }

  public void setMessage(String message) {
    this.message = message;
  }

  public Timestamp getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Timestamp createdAt) {
    this.createdAt = createdAt;
  }

  public Timestamp getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(Timestamp updatedAt) {
    this.updatedAt = updatedAt;
  }
}