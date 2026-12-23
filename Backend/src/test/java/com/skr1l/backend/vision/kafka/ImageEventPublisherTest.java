package com.skr1l.backend.vision.kafka;

import com.skr1l.backend.vision.kafka.dto.ImageEventMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ImageEventPublisherTest {

  @Mock
  private ImageEventProducer producer;

  @InjectMocks
  private ImageEventPublisher publisher;

  @Test
  void publishShouldForwardMessageToProducer() {
    publisher.publishImageEvent(new ImageEventMessage(40L, 30L, "kfc"));

    verify(producer).send(30L, 40L, "kfc");
  }
}
