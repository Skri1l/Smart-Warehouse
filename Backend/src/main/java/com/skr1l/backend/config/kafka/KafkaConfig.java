package com.skr1l.backend.config.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

  public static final String IMAGE_EVENTS_TOPIC = "image-events";

  @Bean
  public NewTopic imageEventsTopic() {
    return TopicBuilder.name(IMAGE_EVENTS_TOPIC)
      .partitions(3)
      .replicas(1)
      .build();
  }
}
