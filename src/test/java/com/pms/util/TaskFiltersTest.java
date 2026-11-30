package com.pms.util;

import com.pms.model.Task;
import org.junit.jupiter.api.Test;
import java.sql.Date;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class TaskFiltersTest {
    @Test void combinedFiltersMatchOnlyTheRequestedWork() {
        Task urgent = task(1, "Review design", "URGENT", "2026-11-30");
        Task low = task(2, "Review notes", "LOW", null);
        assertEquals(List.of(urgent), new TaskFilters("review", "PENDING", "URGENT", "7", "4", "due").apply(List.of(urgent, low)));
        assertTrue(new TaskFilters("missing", null, null, null, null, null).apply(List.of(urgent)).isEmpty());
    }
    @Test void dateSortingKeepsMissingDatesLastAndPriorityUsesBusinessOrder() {
        Task low = task(1, "Alpha", "LOW", null);
        Task urgent = task(2, "Beta", "URGENT", "2026-11-30");
        Task high = task(3, "Gamma", "HIGH", "2026-11-29");
        assertEquals(List.of(high, urgent, low), new TaskFilters(null, null, null, null, null, "due").apply(List.of(low, urgent, high)));
        assertEquals(List.of(urgent, high, low), new TaskFilters(null, null, null, null, null, "priority").apply(List.of(low, urgent, high)));
    }
    @Test void malformedFilterValuesFallBackToSafeDefaults() {
        TaskFilters filters = new TaskFilters("  #1  ", "DROP TABLE", "bad", "-5", "0 OR 1=1", "SQL");
        assertEquals("#1", filters.query());
        assertEquals("", filters.project()); assertEquals("", filters.assignee());
        assertEquals("", filters.status()); assertEquals("due", filters.sort());
    }
    private Task task(int id, String title, String priority, String due) {
        Task task = new Task(); task.setTaskId(id); task.setTitle(title); task.setPriority(priority);
        task.setStatus("PENDING"); task.setProjectId(7); task.setAssigneeId(4);
        if (due != null) task.setDueDate(Date.valueOf(due));
        return task;
    }
}
