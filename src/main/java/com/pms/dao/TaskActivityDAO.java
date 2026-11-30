package com.pms.dao;

import com.pms.model.TaskActivity;
import com.pms.model.User;
import com.pms.util.DBConnection;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public final class TaskActivityDAO {
    /** Uses the caller's transaction so activity and task changes either both persist or neither does. */
    static void record(Connection connection, int taskId, User actor, String action, String detail) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO task_activity (task_id,actor_id,actor_name,action,detail) VALUES (?,?,?,?,?)")) {
            statement.setInt(1, taskId);
            if (actor == null) statement.setNull(2, Types.INTEGER); else statement.setInt(2, actor.getUserId());
            statement.setString(3, actor == null ? "System" : actor.getName());
            statement.setString(4, action);
            statement.setString(5, detail);
            if (statement.executeUpdate() != 1) throw new SQLException("Task activity was not saved");
        }
    }

    public List<TaskActivity> recentForTask(int taskId) {
        List<TaskActivity> activity = new ArrayList<>();
        try (Connection connection = DBConnection.getConnection(); PreparedStatement statement = connection.prepareStatement(
                "SELECT actor_name,action,detail,created_at FROM task_activity WHERE task_id=? ORDER BY activity_id DESC LIMIT 50")) {
            statement.setInt(1, taskId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) activity.add(new TaskActivity(result.getString(1), result.getString(2), result.getString(3), result.getTimestamp(4)));
            }
            return activity;
        } catch (SQLException exception) { throw new DataAccessException(exception); }
    }
}
