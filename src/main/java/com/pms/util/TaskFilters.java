package com.pms.util;

import com.pms.model.Task;
import java.util.*;

/** Applies shareable filters only after the controller has selected authorized tasks. */
public record TaskFilters(String query, String status, String priority, String project, String assignee, String sort) {
    public TaskFilters {
        query = query == null ? "" : query.strip().substring(0, Math.min(query.strip().length(), 150));
        status = Set.of("PENDING", "IN_PROGRESS", "COMPLETED").contains(Objects.toString(status, "")) ? status : "";
        priority = Set.of("LOW", "MEDIUM", "HIGH", "URGENT").contains(Objects.toString(priority, "")) ? priority : "";
        project = number(project, false);
        assignee = number(assignee, true);
        sort = Set.of("due", "priority", "title", "newest").contains(Objects.toString(sort, "")) ? sort : "due";
    }
    private static String number(String value, boolean allowZero) {
        try { int id = Integer.parseInt(value); return id > 0 || (allowZero && id == 0) ? String.valueOf(id) : ""; }
        catch (NumberFormatException exception) { return ""; }
    }
    public List<Task> apply(List<Task> permitted) {
        String term = query.toLowerCase(Locale.ROOT);
        List<Task> results = new ArrayList<>();
        for (Task task : permitted) {
            if ((!status.isEmpty() && !status.equals(task.getStatus())) || (!priority.isEmpty() && !priority.equals(task.getPriority()))
                    || (!project.isEmpty() && task.getProjectId() != Integer.parseInt(project))
                    || (!assignee.isEmpty() && task.getAssigneeId() != Integer.parseInt(assignee))) continue;
            if (!term.isEmpty() && !(Objects.toString(task.getTitle(), "") + " " + Objects.toString(task.getDescription(), "") + " #" + task.getTaskId()).toLowerCase(Locale.ROOT).contains(term)) continue;
            results.add(task);
        }
        Comparator<Task> order = switch (sort) {
            case "title" -> Comparator.comparing(Task::getTitle, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "priority" -> Comparator.comparingInt(task -> switch (Objects.toString(task.getPriority(), "")) { case "URGENT" -> 0; case "HIGH" -> 1; case "MEDIUM" -> 2; default -> 3; });
            case "newest" -> Comparator.comparingInt(Task::getTaskId).reversed();
            default -> Comparator.comparing(Task::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()));
        };
        results.sort(order.thenComparingInt(Task::getTaskId));
        return results;
    }
}
