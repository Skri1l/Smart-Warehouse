package com.skr1l.planning.forecast;

/**
 * Expected regular sales on one day.
 *
 * @param quantity    units expected to be sold
 * @param explanation how the number was obtained, shown to the manager
 */
public record DemandForecast(int quantity, String explanation) {
}
