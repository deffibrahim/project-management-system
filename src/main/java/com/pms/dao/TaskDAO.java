
package com.pms.dao;

import com.pms.model.Task;
import com.pms.util.DBConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class TaskDAO {

    /** Recheck ownership in the write, and change only status to avoid overwriting other edits. */
    public boolean updateStatus(int taskId, String status, com.pms.model.User user) {
        return transaction(connection -> {
            Task before = lockedTask(connection, taskId);
            if (before == null || !canWrite(connection, user, before, before)) return false;
            try (PreparedStatement statement = connection.prepareStatement("UPDATE tasks SET status=? WHERE task_id=?")) {
                statement.setString(1, status); statement.setInt(2, taskId);
                if (statement.executeUpdate() != 1) return false;
            }
            if (!java.util.Objects.equals(before.getStatus(), status)) {
                TaskActivityDAO.record(connection, taskId, user, "STATUS_CHANGED", label(before.getStatus()) + " → " + label(status));
            }
            return true;
        });
    }

    // Builds a Task from the current row of a result set.
    private Task mapTask(ResultSet resultSet) throws SQLException {

        Task task = new Task();

        task.setTaskId(resultSet.getInt("task_id"));
        task.setProjectId(resultSet.getInt("project_id"));
        task.setTitle(resultSet.getString("title"));
        task.setDescription(resultSet.getString("description"));
        task.setAssigneeId(resultSet.getInt("assignee_id"));
        task.setStatus(resultSet.getString("status"));
        task.setPriority(resultSet.getString("priority"));
        task.setDueDate(resultSet.getDate("due_date"));

        return task;
    }

    private String priorityOrDefault(Task task) {

        String priority = task.getPriority();

        return (priority == null || priority.isEmpty())
                ? "MEDIUM"
                : priority;
    }

    // CREATE
    public boolean createTask(Task task) { return createTask(task, null); }

    public boolean createTask(Task task, com.pms.model.User actor) {
        return transaction(connection -> {
            String sql = "INSERT INTO tasks (project_id,title,description,assignee_id,status,priority,due_date) VALUES (?,?,?,?,?,?,?)";
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bindTask(statement, task);
                if (statement.executeUpdate() != 1) return false;
                try (ResultSet generated = statement.getGeneratedKeys()) {
                    if (!generated.next()) throw new SQLException("Task ID was not returned");
                    task.setTaskId(generated.getInt(1));
                }
            }
            TaskActivityDAO.record(connection, task.getTaskId(), actor, "CREATED",
                    "Created with status " + label(task.getStatus()) + ". Assigned to " + assigneeName(connection, task.getAssigneeId()) + ".");
            return true;
        });
    }

    // READ - Get one task
    public Task getTaskById(int taskId) {

        String sql = "SELECT * FROM tasks WHERE task_id = ?";

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, taskId);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (resultSet.next()) {

                    Task task = mapTask(resultSet);

                    return task;
                }
            }

        } catch (SQLException e) {
            throw new DataAccessException(e);
        }

        return null;
    }

    // READ - Get all tasks
    public List<Task> getAllTasks() {

        List<Task> tasks = new ArrayList<>();

        String sql = "SELECT * FROM tasks";

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {

                Task task = mapTask(resultSet);

                tasks.add(task);
            }

        } catch (SQLException e) {
            throw new DataAccessException(e);
        }

        return tasks;
    }

    // UPDATE
    public boolean updateTask(Task task) { return updateTask(task, null); }

    public boolean updateTask(Task task, com.pms.model.User actor) {
        return transaction(connection -> {
            Task before = lockedTask(connection, task.getTaskId());
            if (before == null || !canWrite(connection, actor, before, task)) return false;
            String sql = "UPDATE tasks SET project_id=?,title=?,description=?,assignee_id=?,status=?,priority=?,due_date=? WHERE task_id=?";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bindTask(statement, task); statement.setInt(8, task.getTaskId());
                if (statement.executeUpdate() != 1) return false;
            }
            recordChanges(connection, before, task, actor);
            return true;
        });
    }

    // DELETE
    public boolean deleteTask(int taskId) {

        String sql = "DELETE FROM tasks WHERE task_id = ?";

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, taskId);

            return statement.executeUpdate() == 1;

        } catch (SQLException e) {
            throw new DataAccessException(e);
        }
    }

    // READ - Get tasks assigned to a specific user
    public List<Task> getTasksByAssigneeId(int assigneeId) {

        List<Task> tasks = new ArrayList<>();

        String sql = "SELECT * FROM tasks WHERE assignee_id = ?";

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, assigneeId);

            try (ResultSet resultSet = statement.executeQuery()) {

                while (resultSet.next()) {

                    Task task = mapTask(resultSet);

                    tasks.add(task);
                }
            }

        } catch (SQLException e) {
            throw new DataAccessException(e);
        }

        return tasks;
    }

    // READ - Get tasks belonging to projects managed by a specific manager
    public List<Task> getTasksByProjectManagerId(int managerId) {

        List<Task> tasks = new ArrayList<>();

        String sql = "SELECT t.* " +
                "FROM tasks t " +
                "JOIN projects p ON t.project_id = p.project_id " +
                "WHERE p.manager_id = ?";

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, managerId);

            try (ResultSet resultSet = statement.executeQuery()) {

                while (resultSet.next()) {

                    Task task = mapTask(resultSet);

                    tasks.add(task);
                }
            }

        } catch (SQLException e) {
            throw new DataAccessException(e);
        }

        return tasks;
    }
    // Read tasks belonging to a single project.
    public List<Task> getTasksByProjectId(int projectId) {
        List<Task> tasks = new ArrayList<>();
        String sql = "SELECT * FROM tasks WHERE project_id = ? ORDER BY task_id DESC";
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, projectId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) tasks.add(mapTask(resultSet));
            }
        } catch (SQLException e) {
            throw new DataAccessException(e);
        }
        return tasks;
    }


    private void bindTask(PreparedStatement statement, Task task) throws SQLException {
        statement.setInt(1, task.getProjectId()); statement.setString(2, task.getTitle());
        statement.setString(3, task.getDescription());
        if (task.getAssigneeId() > 0) statement.setInt(4, task.getAssigneeId()); else statement.setNull(4, Types.INTEGER);
        statement.setString(5, task.getStatus()); statement.setString(6, priorityOrDefault(task));
        statement.setDate(7, task.getDueDate());
    }

    private Task lockedTask(Connection connection, int id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM tasks WHERE task_id=? FOR UPDATE")) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) { return result.next() ? mapTask(result) : null; }
        }
    }

    private boolean manages(Connection connection, int projectId, int userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT manager_id FROM projects WHERE project_id=? FOR UPDATE")) {
            statement.setInt(1, projectId);
            try (ResultSet result = statement.executeQuery()) { return result.next() && result.getInt(1) == userId; }
        }
    }

    private boolean canWrite(Connection connection, com.pms.model.User actor, Task before, Task after) throws SQLException {
        if (actor == null || "ADMIN".equals(actor.getRole())) return true;
        if ("PROJECT_MANAGER".equals(actor.getRole())) {
            return manages(connection, before.getProjectId(), actor.getUserId())
                    && (before.getProjectId() == after.getProjectId() || manages(connection, after.getProjectId(), actor.getUserId()));
        }
        return "TEAM_MEMBER".equals(actor.getRole()) && before.getAssigneeId() == actor.getUserId()
                && before.getProjectId() == after.getProjectId() && before.getAssigneeId() == after.getAssigneeId()
                && java.util.Objects.equals(before.getTitle(), after.getTitle())
                && java.util.Objects.equals(before.getDescription(), after.getDescription())
                && java.util.Objects.equals(before.getPriority(), after.getPriority())
                && java.util.Objects.equals(before.getDueDate(), after.getDueDate());
    }

    private String assigneeName(Connection connection, int id) throws SQLException {
        if (id <= 0) return "Unassigned";
        try (PreparedStatement statement = connection.prepareStatement("SELECT name FROM users WHERE user_id=?")) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) { return result.next() ? result.getString(1) : "User #" + id; }
        }
    }

    private String label(String value) { return value == null ? "Unknown" : value.replace('_', ' ').toLowerCase(java.util.Locale.ROOT); }

    private void recordChanges(Connection connection, Task before, Task after, com.pms.model.User actor) throws SQLException {
        if (!java.util.Objects.equals(before.getStatus(), after.getStatus()))
            TaskActivityDAO.record(connection, after.getTaskId(), actor, "STATUS_CHANGED", label(before.getStatus()) + " → " + label(after.getStatus()));
        if (before.getAssigneeId() != after.getAssigneeId())
            TaskActivityDAO.record(connection, after.getTaskId(), actor, "ASSIGNEE_CHANGED",
                    assigneeName(connection, before.getAssigneeId()) + " → " + assigneeName(connection, after.getAssigneeId()));
        List<String> fields = new ArrayList<>();
        if (!java.util.Objects.equals(before.getTitle(), after.getTitle())) fields.add("title");
        if (!java.util.Objects.equals(before.getDescription(), after.getDescription())) fields.add("description");
        if (!java.util.Objects.equals(before.getPriority(), priorityOrDefault(after))) fields.add("priority");
        if (!java.util.Objects.equals(before.getDueDate(), after.getDueDate())) fields.add("due date");
        if (before.getProjectId() != after.getProjectId()) fields.add("project");
        if (!fields.isEmpty()) TaskActivityDAO.record(connection, after.getTaskId(), actor, "DETAILS_UPDATED", "Updated " + String.join(", ", fields) + ".");
    }

    @FunctionalInterface private interface Write { boolean run(Connection connection) throws SQLException; }
    private boolean transaction(Write write) {
        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                boolean result = write.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException exception) {
                try { connection.rollback(); } catch (SQLException rollback) { exception.addSuppressed(rollback); }
                throw exception;
            }
        } catch (SQLException exception) { throw new DataAccessException(exception); }
    }

}
