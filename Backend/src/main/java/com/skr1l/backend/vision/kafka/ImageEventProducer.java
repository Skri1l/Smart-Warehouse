package com.skr1l.backend.vision.kafka;

import com.skr1l.backend.config.kafka.KafkaConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ImageEventProducer {

  private final KafkaTemplate<String, String> kafkaTemplate;

  public void send(Long shelfId, Long imageEventId) {
    kafkaTemplate.send(KafkaConfig.IMAGE_EVENTS_TOPIC, String.valueOf(shelfId), String.valueOf(imageEventId));
  }
}
