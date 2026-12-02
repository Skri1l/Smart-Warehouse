package com.skr1l.planning.client.dto;

import java.time.LocalDate;

/** Units sold on one day. Days without sales are not listed. */
public record DailySalesDto(LocalDate date, int quantity) {
}
