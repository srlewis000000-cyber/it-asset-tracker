package com.slewis.assettracker.ui;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Prompts the user and keeps asking until the answer is valid, so the menu code never
 * has to deal with bad input. Takes plain streams so tests can feed it scripted input.
 */
public class InputReader {

    /** Thrown when the input stream ends (Ctrl+D / Ctrl+Z, or the end of a piped script). */
    public static class InputClosedException extends RuntimeException {
        public InputClosedException() {
            super("Input closed");
        }
    }

    private final BufferedReader in;
    private final PrintStream out;
    private final boolean echo;

    /**
     * @param echo print each line that was read, so a session driven by a piped
     *             script reads like an interactive one
     */
    public InputReader(InputStream in, PrintStream out, boolean echo) {
        this.in = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        this.out = out;
        this.echo = echo;
    }

    public String line(String prompt) {
        out.print(prompt);
        out.flush();
        try {
            String text = in.readLine();
            if (text == null) {
                throw new InputClosedException();
            }
            if (echo) {
                out.println(text);
            }
            return text.trim();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String required(String prompt) {
        while (true) {
            String text = line(prompt);
            if (!text.isEmpty()) {
                return text;
            }
            out.println("  This field is required.");
        }
    }

    /** Returns null when the user just presses Enter. */
    public String optional(String prompt) {
        String text = line(prompt);
        return text.isEmpty() ? null : text;
    }

    public int integer(String prompt, int min, int max) {
        return readInt(prompt, null, min, max);
    }

    /** Like integer(), but pressing Enter gives the default value. */
    public int integerOrDefault(String prompt, int defaultValue, int min, int max) {
        return readInt(prompt, defaultValue, min, max);
    }

    private int readInt(String prompt, Integer defaultValue, int min, int max) {
        while (true) {
            String text = line(prompt);
            if (text.isEmpty() && defaultValue != null) {
                return defaultValue;
            }
            try {
                int value = Integer.parseInt(text);
                if (value >= min && value <= max) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                // fall through to the message below
            }
            out.println("  Enter a whole number from " + min + " to " + max + ".");
        }
    }

    /** Reads a yyyy-MM-dd date. If optional, a blank answer returns null. */
    public LocalDate date(String prompt, boolean optional) {
        while (true) {
            String text = line(prompt);
            if (text.isEmpty() && optional) {
                return null;
            }
            try {
                return LocalDate.parse(text);
            } catch (DateTimeParseException e) {
                out.println("  Use the format YYYY-MM-DD, for example 2026-01-31.");
            }
        }
    }

    /** Shows the enum values as a numbered list and accepts either the number or the name. */
    public <E extends Enum<E>> E choice(String label, Class<E> type) {
        E[] options = type.getEnumConstants();
        StringBuilder menu = new StringBuilder(label).append(" (");
        for (int i = 0; i < options.length; i++) {
            menu.append(i > 0 ? ", " : "").append(i + 1).append("=").append(options[i].name());
        }
        menu.append("): ");
        while (true) {
            String text = line(menu.toString()).toUpperCase();
            for (int i = 0; i < options.length; i++) {
                if (text.equals(String.valueOf(i + 1)) || text.equals(options[i].name())) {
                    return options[i];
                }
            }
            out.println("  Pick one of the listed options.");
        }
    }

    public boolean confirm(String prompt) {
        while (true) {
            String text = line(prompt + " (y/n): ").toLowerCase();
            if (text.equals("y") || text.equals("yes")) {
                return true;
            }
            if (text.equals("n") || text.equals("no")) {
                return false;
            }
            out.println("  Please answer y or n.");
        }
    }
}
