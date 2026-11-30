package com.pms.util;

import java.sql.Date;
import java.time.LocalDate;
import java.time.DateTimeException;

/** Strict calendar dates; java.sql.Date.valueOf(String) can normalize impossible dates. */
public final class InputDates {
    private InputDates() { }

    public static Date parse(String value) {
        try {
            LocalDate date = LocalDate.parse(value.trim());
            if (date.getYear() < 1000 || date.getYear() > 9999) {
                throw new IllegalArgumentException("Date must be between years 1000 and 9999");
            }
            return Date.valueOf(date);
        } catch (DateTimeException exception) {
            throw new IllegalArgumentException("Invalid calendar date", exception);
        }
    }
}
