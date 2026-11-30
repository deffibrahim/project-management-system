package com.pms.model;

import org.junit.jupiter.api.Test;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class WorkspaceSummaryTest {
    @Test void completedTasksAreExcludedFromDeadlineAlertsAndBoundaryDatesAreIncluded() {
        WorkspaceSummary summary = new WorkspaceSummary(List.of(
                task("PENDING", -1), task("IN_PROGRESS", 0), task("PENDING", 3),
                task("PENDING", 4), task("COMPLETED", -2)));
        assertEquals(1, summary.getOverdue());
        assertEquals(2, summary.getDueSoon());
        assertEquals(1, summary.getInProgress());
        assertEquals(20, summary.getCompletionPercent());
        assertEquals(0, new WorkspaceSummary(List.of()).getCompletionPercent());
    }
    private Task task(String status, int days) {
        Task task = new Task();
        task.setStatus(status);
        task.setDueDate(Date.valueOf(LocalDate.now().plusDays(days)));
        return task;
    }
}
