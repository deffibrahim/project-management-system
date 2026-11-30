package com.pms.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InputDatesTest {
    @Test void impossibleDatesAreRejectedRatherThanShiftedIntoAnotherMonth() {
        for (String date : new String[]{"2026-02-30", "2025-02-29", "2026-04-31", "2026-13-01", "0999-01-01"}) {
            assertThrows(IllegalArgumentException.class, () -> InputDates.parse(date), date);
        }
        assertEquals("2028-02-29", InputDates.parse("2028-02-29").toString());
    }
}
