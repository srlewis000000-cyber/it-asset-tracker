package com.slewis.assettracker.model;

/** Small string checks shared by the model classes. */
final class Text {
    private Text() {
    }

    /** Trims the value and rejects null or blank input with a readable message. */
    static String required(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }
        return value.trim();
    }

    /** Trims the value, turning blank input into null. */
    static String optional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
