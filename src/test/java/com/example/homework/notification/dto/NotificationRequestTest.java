package com.example.homework.notification.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.json.JsonMapper;

import com.example.homework.notification.model.NotificationChannel;

@SpringBootTest
class NotificationRequestTest {

  @Autowired
  private JsonMapper mapper;

  @Test
  void channelIsCaseInsensitive() {
    NotificationRequest request = mapper.readValue(
        "{\"channel\":\"email\",\"target\":\"a@b.com\",\"payload\":\"hi\"}", NotificationRequest.class);

    assertThat(request.channel()).isEqualTo(NotificationChannel.EMAIL);
  }

  @Test
  void unsupportedChannelIsRejected() {
    assertThatThrownBy(() -> mapper.readValue(
        "{\"channel\":\"FAX\",\"target\":\"a@b.com\",\"payload\":\"hi\"}", NotificationRequest.class))
        .isInstanceOf(InvalidFormatException.class)
        .hasMessageContaining("FAX");
  }
}
