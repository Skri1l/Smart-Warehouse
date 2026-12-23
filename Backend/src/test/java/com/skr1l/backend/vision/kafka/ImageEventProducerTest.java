package com.skr1l.backend.vision.kafka;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.skr1l.backend.config.kafka.KafkaConfig;
import com.skr1l.backend.vision.kafka.dto.ImageEventMessage;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImageEventProducerTest {

  private static final ImageEventMessage MESSAGE = new ImageEventMessage(40L, 30L, "kfc");

  private final Logger logger = (Logger) LoggerFactory.getLogger(ImageEventProducer.class);
  private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

  @Mock
  private KafkaTemplate<String, ImageEventMessage> kafkaTemplate;

  @InjectMocks
  private ImageEventProducer producer;

  @BeforeEach
  void setUp() {
    appender.start();
    logger.setLevel(Level.INFO);
    logger.addAppender(appender);
  }

  @AfterEach
  void tearDown() {
    logger.detachAppender(appender);
    logger.setLevel(null);
  }

  @Test
  void sendShouldUseShelfIdAsKeyAndLogDelivery() {
    var metadata = new RecordMetadata(new TopicPartition(KafkaConfig.IMAGE_EVENTS_TOPIC, 2), 5L, 0, 0L, 0, 0);
    var result = new SendResult<>(new ProducerRecord<>(KafkaConfig.IMAGE_EVENTS_TOPIC, "30", MESSAGE), metadata);
    when(kafkaTemplate.send(KafkaConfig.IMAGE_EVENTS_TOPIC, "30", MESSAGE))
      .thenReturn(CompletableFuture.completedFuture(result));

    producer.send(30L, 40L, "kfc");

    ILoggingEvent logged = appender.list.getFirst();
    assertEquals(Level.INFO, logged.getLevel());
    assertTrue(logged.getFormattedMessage().contains("Partition = 2, Offset = 5"), logged.getFormattedMessage());
  }

  @Test
  void sendShouldLogDeliveryFailure() {
    when(kafkaTemplate.send(KafkaConfig.IMAGE_EVENTS_TOPIC, "30", MESSAGE))
      .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker is down")));

    producer.send(30L, 40L, "kfc");

    ILoggingEvent logged = appender.list.getFirst();
    assertEquals(Level.ERROR, logged.getLevel());
    assertEquals("broker is down", logged.getThrowableProxy().getMessage());
  }
}
