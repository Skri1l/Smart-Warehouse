package com.skr1l.backend.vision.kafka;

import com.skr1l.backend.company.CompanyTenantResolver;
import com.skr1l.backend.config.kafka.KafkaConfig;
import com.skr1l.backend.vision.CameraImageProcessingService;
import com.skr1l.backend.vision.kafka.dto.ImageEventMessage;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ImageEventListenerTest {

  private final CompanyTenantResolver tenantResolver = new CompanyTenantResolver();

  @Mock
  private CameraImageProcessingService processingService;

  @InjectMocks
  private ImageEventListener listener;

  @Test
  void consumeShouldProcessMessageOnBehalfOfItsCompany() {
    ImageEventMessage message = new ImageEventMessage(40L, 30L, "kfc");
    AtomicReference<String> tenant = new AtomicReference<>();
    doAnswer(invocation -> {
      tenant.set(tenantResolver.resolveCurrentTenantIdentifier());
      return null;
    }).when(processingService).process(message);

    listener.consumeImageEvent(record(message));

    assertEquals("kfc", tenant.get());
    assertEquals(CompanyTenantResolver.NO_COMPANY, tenantResolver.resolveCurrentTenantIdentifier());
  }

  @Test
  void consumeShouldPropagateFailureSoKafkaCanRetry() {
    ImageEventMessage message = new ImageEventMessage(40L, 30L, "kfc");
    RuntimeException failure = new IllegalStateException("vision is down");
    doThrow(failure).when(processingService).process(message);

    assertSame(failure, assertThrows(IllegalStateException.class, () -> listener.consumeImageEvent(record(message))));
    assertEquals(CompanyTenantResolver.NO_COMPANY, tenantResolver.resolveCurrentTenantIdentifier());
  }

  @Test
  void consumeShouldRejectMessageWithoutCompany() {
    assertThrows(IllegalArgumentException.class,
      () -> listener.consumeImageEvent(record(new ImageEventMessage(40L, 30L, null))));
    verifyNoInteractions(processingService);
  }

  private ConsumerRecord<String, ImageEventMessage> record(ImageEventMessage message) {
    return new ConsumerRecord<>(KafkaConfig.IMAGE_EVENTS_TOPIC, 0, 5L, "30", message);
  }
}
