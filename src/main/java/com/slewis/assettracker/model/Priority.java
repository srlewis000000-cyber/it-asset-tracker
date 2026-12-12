package com.slewis.assettracker.model;

/** Ticket priority, declared from least to most urgent so compareTo() can be used for sorting. */
public enum Priority {
    LOW, MEDIUM, HIGH, CRITICAL
}
