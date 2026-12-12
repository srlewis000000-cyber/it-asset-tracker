package com.slewis.assettracker.db;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * SQLite has no real date type, so dates live in TEXT columns. This class keeps the
 * format in one place: 'YYYY-MM-DD' for dates and 'YYYY-MM-DD HH:MM:SS' for timestamps,
 * which is the same format SQLite's own datetime() function produces.
 */
public final class SqlTime {
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private SqlTime() {
    }

    public static String format(LocalDateTime value) {
        return value == null ? null : value.format(TIMESTAMP);
    }

    public static String format(LocalDate value) {
        return value == null ? null : value.toString();
    }

    public static LocalDateTime parseTimestamp(String text) {
        return text == null ? null : LocalDateTime.parse(text, TIMESTAMP);
    }

    public static LocalDate parseDate(String text) {
        return text == null ? null : LocalDate.parse(text);
    }
}
