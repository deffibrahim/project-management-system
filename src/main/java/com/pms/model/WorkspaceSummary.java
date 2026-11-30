package com.pms.model;

import java.time.LocalDate;
import java.util.List;

/** Live dashboard counts, computed only from tasks the signed-in user can see. */
public final class WorkspaceSummary {
    private final int total, completed, inProgress, overdue, dueSoon;

    public WorkspaceSummary(List<Task> tasks) {
        int done = 0, active = 0, late = 0, soon = 0;
        LocalDate today = LocalDate.now();
        for (Task task : tasks) {
            if ("COMPLETED".equals(task.getStatus())) { done++; continue; }
            if ("IN_PROGRESS".equals(task.getStatus())) active++;
            if (task.getDueDate() != null) {
                LocalDate due = task.getDueDate().toLocalDate();
                if (due.isBefore(today)) late++;
                else if (!due.isAfter(today.plusDays(3))) soon++;
            }
        }
        total = tasks.size(); completed = done; inProgress = active; overdue = late; dueSoon = soon;
    }
    public int getTotal() { return total; }
    public int getCompleted() { return completed; }
    public int getInProgress() { return inProgress; }
    public int getOverdue() { return overdue; }
    public int getDueSoon() { return dueSoon; }
    public int getCompletionPercent() { return total == 0 ? 0 : (int) Math.round(completed * 100.0 / total); }
}
