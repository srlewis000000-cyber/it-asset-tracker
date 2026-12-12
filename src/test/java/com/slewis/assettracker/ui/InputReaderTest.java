package com.slewis.assettracker.ui;

import com.slewis.assettracker.model.Priority;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InputReaderTest {
    private final ByteArrayOutputStream output = new ByteArrayOutputStream();

    private InputReader readerFor(String typed) {
        return new InputReader(new ByteArrayInputStream(typed.getBytes(StandardCharsets.UTF_8)),
                new PrintStream(output, true, StandardCharsets.UTF_8), false);
    }

    private String printed() {
        return output.toString(StandardCharsets.UTF_8);
    }

    @Test
    void integerKeepsAskingUntilValueIsInRange() {
        InputReader in = readerFor("abc\n9\n3\n");
        assertEquals(3, in.integer("Choose: ", 0, 5));
        assertEquals(2, printed().split("Enter a whole number", -1).length - 1);
    }

    @Test
    void blankAnswerUsesDefault() {
        assertEquals(30, readerFor("\n").integerOrDefault("Days: ", 30, 1, 365));
    }

    @Test
    void dateMustBeIsoFormat() {
        InputReader in = readerFor("12/31/2026\n2026-12-31\n\n");
        assertEquals(LocalDate.of(2026, 12, 31), in.date("Date: ", false));
        assertNull(in.date("Optional date: ", true));
        assertTrue(printed().contains("YYYY-MM-DD"));
    }

    @Test
    void choiceAcceptsNumberOrName() {
        InputReader in = readerFor("7\n4\nmedium\n");
        assertEquals(Priority.CRITICAL, in.choice("Priority", Priority.class));
        assertEquals(Priority.MEDIUM, in.choice("Priority", Priority.class));
        assertTrue(printed().contains("Pick one of the listed options"));
    }

    @Test
    void requiredRejectsBlankAndOptionalAllowsIt() {
        InputReader in = readerFor("   \nIT-1001\n\n");
        assertEquals("IT-1001", in.required("Tag: "));
        assertNull(in.optional("Note: "));
    }

    @Test
    void confirmAcceptsYesOrNo() {
        InputReader in = readerFor("maybe\nY\nno\n");
        assertTrue(in.confirm("Sure?"));
        assertFalse(in.confirm("Sure?"));
    }

    @Test
    void endOfInputIsReportedInsteadOfLoopingForever() {
        InputReader in = readerFor("");
        assertThrows(InputReader.InputClosedException.class, () -> in.integer("Choose: ", 0, 5));
    }
}
