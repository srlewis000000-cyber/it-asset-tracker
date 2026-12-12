package com.slewis.assettracker.report;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A finished report: a title, column headers and rows of text. The console prints it as a
 * table and the same object can be written to CSV, so every report gets export for free.
 */
public final class Report {
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?");

    private final String title;
    private final List<String> headers;
    private final List<List<String>> rows = new ArrayList<>();

    public Report(String title, String... headers) {
        this.title = title;
        this.headers = List.of(headers);
    }

    public Report addRow(Object... values) {
        if (values.length != headers.size()) {
            throw new IllegalArgumentException("Expected " + headers.size() + " values but got " + values.length);
        }
        rows.add(Arrays.stream(values).map(v -> v == null ? "" : String.valueOf(v)).toList());
        return this;
    }

    public String getTitle() { return title; }
    public List<String> getHeaders() { return headers; }
    public List<List<String>> getRows() { return Collections.unmodifiableList(rows); }

    public String toCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append(csvLine(headers));
        for (List<String> row : rows) {
            sb.append(csvLine(row));
        }
        return sb.toString();
    }

    public void writeCsv(Path file) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(file, toCsv(), StandardCharsets.UTF_8);
    }

    private static String csvLine(List<String> fields) {
        return fields.stream().map(Report::csvField).collect(Collectors.joining(",")) + "\n";
    }

    /**
     * Quotes a field when it contains a comma, quote or line break (RFC 4180).
     * Text that starts with = + - or @ gets a leading apostrophe so a spreadsheet won't
     * run it as a formula (CSV injection). Plain negative numbers are left alone.
     */
    static String csvField(String value) {
        String v = value;
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0 && !NUMBER.matcher(v).matches()) {
            v = "'" + v;
        }
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
