package com.skr1l.backend.vision.kafka;

import com.skr1l.backend.company.CompanyTenantResolver;
import com.skr1l.backend.config.kafka.KafkaConfig;
import com.skr1l.backend.logging.AppLogger;
import com.skr1l.backend.logging.LoggerFactory;
import com.skr1l.backend.vision.CameraImageProcessingService;
import com.skr1l.backend.vision.kafka.dto.ImageEventMessage;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ImageEventListener {

  private static final AppLogger log = LoggerFactory.getLogger(ImageEventListener.class);

  private final CameraImageProcessingService cameraImageProcessingService;

  @KafkaListener(topics = KafkaConfig.IMAGE_EVENTS_TOPIC)
  public void consumeImageEvent(ConsumerRecord<String, ImageEventMessage> record) {

    ImageEventMessage message = record.value();
    int partitionNumber = record.partition();
    long offset = record.offset();

    Long imageEventId = message.imageEventId();
    Long shelfId = message.shelfId();
    String companyAlias = message.companyAlias();

    log.info("Received image event: shelfId = " + shelfId + ", imageEventId = " + imageEventId +
      ", partition = " + partitionNumber + ", offset = " + offset + ", companyAlias = " + companyAlias);

    CompanyTenantResolver.asCompany(companyAlias, () -> {
      cameraImageProcessingService.process(message);
      return null;
    }
    );
  }
}
