package com.skr1l.backend.vision.kafka;

import com.skr1l.backend.config.kafka.KafkaConfig;
import com.skr1l.backend.logging.AppLogger;
import com.skr1l.backend.logging.LoggerFactory;
import com.skr1l.backend.vision.kafka.dto.ImageEventMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ImageEventProducer {

  private static final AppLogger log = LoggerFactory.getLogger(ImageEventProducer.class);

  private final KafkaTemplate<String, ImageEventMessage> kafkaTemplate;

  public void send(Long shelfId, Long imageEventId, String companyAlias) {

    ImageEventMessage message = new ImageEventMessage(imageEventId,shelfId,companyAlias);

    kafkaTemplate.send(KafkaConfig.IMAGE_EVENTS_TOPIC, String.valueOf(shelfId), message)
      .whenComplete((result, exception) -> {

        if (exception == null) {
          log.info("ShelfId = " + shelfId + ", Image Event ID = " + imageEventId + ", Topic = " +
            result.getRecordMetadata().topic() + ", Partition = " + result.getRecordMetadata().partition() +
            ", Offset = " + result.getRecordMetadata().offset() + ", companyAlias = " + companyAlias);
        } else {
          log.error("Failed to send image event", exception);
        }
      });
  }
}
