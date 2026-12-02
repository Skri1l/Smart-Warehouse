package com.skr1l.planning.client.dto;

import java.util.List;

/** What the Backend did with the recommendations of a run. */
public record ImportResultDto(int created, int updated, int skipped, int removed, List<String> unknownSkus) {
}
