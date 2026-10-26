package com.example.homework.notification.sender;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.example.homework.notification.model.NotificationChannel;

@Component
public class EmailSender implements NotificationSender {

  private static final Logger log = LoggerFactory.getLogger(EmailSender.class);

  @Override
  public NotificationChannel channel() {
    return NotificationChannel.EMAIL;
  }

  @Override
  public void send(String target, String payload) throws Exception {
    if (target != null && target.contains("error")) {
      throw new RuntimeException("SMTP Timeout");
    }
    log.info("Email sent to {}", target);
  }
}
