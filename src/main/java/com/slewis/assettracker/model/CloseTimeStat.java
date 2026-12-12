package com.slewis.assettracker.model;

/** Result row for the "average time to close" report. */
public record CloseTimeStat(Priority priority, int closedCount, double averageHours) {
}
