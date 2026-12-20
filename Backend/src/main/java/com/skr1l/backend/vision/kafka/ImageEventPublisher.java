package com.skr1l.backend.vision.kafka;

import com.skr1l.backend.vision.kafka.dto.ImageEventMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class ImageEventPublisher {

  private final ImageEventProducer imageEventProducer;

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void publishImageEvent(ImageEventMessage message) {
    imageEventProducer.send(message.shelfId(), message.imageEventId(), message.companyAlias());
  }
}
