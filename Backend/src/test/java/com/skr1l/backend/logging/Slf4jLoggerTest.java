package com.skr1l.backend.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class Slf4jLoggerTest {

  private final Logger logger = (Logger) org.slf4j.LoggerFactory.getLogger(Slf4jLoggerTest.class);
  private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

  @BeforeEach
  void setUp() {
    appender.start();
    logger.setLevel(Level.DEBUG);
    logger.addAppender(appender);
  }

  @AfterEach
  void tearDown() {
    logger.detachAppender(appender);
    logger.setLevel(null);
  }

  @Test
  void shouldWriteMessagesWithMatchingLevels() {
    AppLogger log = LoggerFactory.getLogger(Slf4jLoggerTest.class);

    log.debug("debug message");
    log.info("info message");
    log.warn("warn message");
    log.error("error message", new IllegalStateException("cause"));

    assertEquals(List.of(Level.DEBUG, Level.INFO, Level.WARN, Level.ERROR),
      appender.list.stream().map(ILoggingEvent::getLevel).toList());
    assertEquals(List.of("debug message", "info message", "warn message", "error message"),
      appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList());
    assertEquals("cause", appender.list.getLast().getThrowableProxy().getMessage());
  }
}
