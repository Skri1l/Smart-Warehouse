package com.skr1l.planning.client.dto;

import com.skr1l.planning.dto.RecommendationDto;

import java.util.List;

/** Body of POST /planning/recommendations on the Backend. */
public record RecommendationBatchDto(List<String> skus, List<RecommendationDto> recommendations) {
}
