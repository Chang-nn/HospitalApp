package com.mnu.hospital.api;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Checks date and time labels shown during schedule selection. */
public class DateTimeTextTest {
    @Test
    public void formatsDateWithKoreanWeekday() {
        assertEquals("12/10 (목)", DateTimeText.date("2026-12-10"));
    }

    @Test
    public void formatsSlotStartAndEndWithLeadingZeros() {
        assertEquals("01/02 09:05", DateTimeText.dateTime("2026-01-02T09:05:00"));
        assertEquals("09:35", DateTimeText.time("2026-01-02T09:35:00"));
    }

    @Test
    public void returnsUnrecognizedLabelsWithoutThrowing() {
        assertEquals("invalid", DateTimeText.date("invalid"));
        assertEquals("invalid", DateTimeText.dateTime("invalid"));
        assertEquals("invalid", DateTimeText.time("invalid"));
    }
}
