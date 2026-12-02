package com.skr1l.backend.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record ProductRequestDto(

        @NotBlank String sku,

        @NotBlank String name,

        String description,

        @Positive Integer shelfLifeDays) {
}
