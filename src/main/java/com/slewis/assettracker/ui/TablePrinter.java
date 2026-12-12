package com.slewis.assettracker.ui;

import com.slewis.assettracker.report.Report;

import java.util.List;

/** Formats a Report as a fixed-width text table for the console. */
public final class TablePrinter {
    private static final int MAX_WIDTH = 40;

    private TablePrinter() {
    }

    public static String format(Report report) {
        List<String> headers = report.getHeaders();
        List<List<String>> rows = report.getRows();
        int[] widths = new int[headers.size()];
        for (int c = 0; c < widths.length; c++) {
            widths[c] = headers.get(c).length();
            for (List<String> row : rows) {
                widths[c] = Math.max(widths[c], Math.min(MAX_WIDTH, row.get(c).length()));
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append(report.getTitle()).append('\n');
        appendRow(sb, headers, widths);
        for (int c = 0; c < widths.length; c++) {
            sb.append(c > 0 ? "  " : "").append("-".repeat(widths[c]));
        }
        sb.append('\n');
        if (rows.isEmpty()) {
            sb.append("(no rows)\n");
        }
        for (List<String> row : rows) {
            appendRow(sb, row, widths);
        }
        return sb.toString();
    }

    private static void appendRow(StringBuilder sb, List<String> cells, int[] widths) {
        StringBuilder line = new StringBuilder();
        for (int c = 0; c < widths.length; c++) {
            String cell = cells.get(c).replace('\n', ' ');
            if (cell.length() > widths[c]) {
                cell = cell.substring(0, widths[c] - 3) + "...";
            }
            line.append(c > 0 ? "  " : "").append(String.format("%-" + widths[c] + "s", cell));
        }
        sb.append(line.toString().stripTrailing()).append('\n');
    }
}
