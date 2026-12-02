package com.skr1l.planning.client.dto;

import java.time.LocalDate;

/** Stock usable up to and including {@code expirationDate}; {@code null} means it does not expire. */
public record StockBatchDto(int quantity, LocalDate expirationDate) {
}
