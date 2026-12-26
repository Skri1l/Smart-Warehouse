package com.skr1l.backend.vision.kafka.dto;

public record ImageEventMessage(
  Long imageEventId,
  Long shelfId,
  String companyAlias
) {
}
