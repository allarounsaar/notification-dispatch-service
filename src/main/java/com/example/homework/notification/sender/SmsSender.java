package com.example.homework.notification.sender;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.example.homework.notification.model.NotificationChannel;

@Component
public class SmsSender implements NotificationSender {

  private static final Logger log = LoggerFactory.getLogger(SmsSender.class);

  @Override
  public NotificationChannel channel() {
    return NotificationChannel.SMS;
  }

  @Override
  public void send(String target, String payload) {
    log.info("SMS sent to {}", target);
  }
}
