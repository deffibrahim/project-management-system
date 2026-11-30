package com.pms.integration;

import com.pms.dao.*;
import com.pms.model.*;
import com.pms.util.DBConnection;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

/** Opt-in tests. The configured database must be disposable and named pms_test. */
@EnabledIfSystemProperty(named = "pms.mysql.tests", matches = "true")
class MySqlPersistenceIT {
    @BeforeAll static void schema() throws Exception {
        // Require explicit configuration; never fall back to the application's pms_db.
        String url = System.getenv("PMS_DB_URL");
        if (url == null) url = System.getProperty("PMS_DB_URL");
        assertNotNull(url, "Set PMS_DB_URL to a disposable pms_test database");
        assertTrue(url.matches("jdbc:mysql://[^/]+/pms_test(?:\\?.*)?"), "Only pms_test is allowed");
        try (Connection connection = DBConnection.getConnection(); Statement sql = connection.createStatement()) {
            assertEquals("pms_test", connection.getCatalog());
            for (String table : new String[]{"task_activity", "task_comments", "user_preferences", "tasks", "projects", "system_settings", "users"}) {
                sql.execute("DROP TABLE IF EXISTS " + table);
            }
            String schema = Files.readString(Path.of("database/schema.sql"));
            schema = schema.replaceAll("(?m)^--.*$", "");
            for (String statement : schema.split(";")) {
                String trimmed = statement.trim();
                if (!trimmed.isEmpty() && !trimmed.startsWith("CREATE DATABASE") && !trimmed.startsWith("USE ")) {
                    sql.execute(trimmed);
                }
            }
        }
    }

    @BeforeEach void reset() throws Exception {
        try (Connection connection = DBConnection.getConnection(); Statement sql = connection.createStatement()) {
            for (String table : new String[]{"task_activity", "task_comments", "user_preferences", "tasks", "projects", "system_settings", "users"}) {
                sql.executeUpdate("DELETE FROM " + table);
            }
            sql.executeUpdate("INSERT INTO users(user_id,name,email,password,role) VALUES (1,'Member','member@example.test','legacy','TEAM_MEMBER')");
            sql.executeUpdate("INSERT INTO projects(project_id,title,status) VALUES (1,'Test project','PLANNED')");
            sql.executeUpdate("INSERT INTO tasks(task_id,project_id,title,status,priority) VALUES (1,1,'Test task','PENDING','MEDIUM')");
        }
    }

    @Test void taskUpdatesDistinguishExistingUnchangedAndMissingRows() {
        TaskDAO dao = new TaskDAO();
        Task task = dao.getTaskById(1);
        assertTrue(dao.updateTask(task), "Saving an unchanged existing task succeeds");
        task.setStatus("IN_PROGRESS");
        assertTrue(dao.updateTask(task));
        assertEquals("IN_PROGRESS", dao.getTaskById(1).getStatus());
        task.setTaskId(99999);
        assertFalse(dao.updateTask(task), "Missing records cannot report success");
    }

    @Test void projectUserAndSettingUpdatesRejectMissingRows() {
        ProjectDAO projects = new ProjectDAO();
        Project project = projects.getProjectById(1);
        assertTrue(projects.updateProject(project));
        project.setProjectId(99999);
        assertFalse(projects.updateProject(project));
        UserDAO users = new UserDAO();
        User user = users.getUserById(1);
        user.setPassword(null);
        assertTrue(users.updateUser(user));
        user.setUserId(99999);
        assertFalse(users.updateUser(user));
        SystemSettingsDAO settings = new SystemSettingsDAO();
        assertTrue(settings.saveValue("test", "value"));
        SystemSetting setting = settings.getAllSettings().get(0);
        assertTrue(settings.updateSetting(setting));
        setting.setSettingId(99999);
        assertFalse(settings.updateSetting(setting));
    }

    @Test void repeatedUpsertsSucceed() {
        SystemSettingsDAO settings = new SystemSettingsDAO();
        assertTrue(settings.saveValue("test", "same"));
        assertTrue(settings.saveValue("test", "same"));
        UserPreferences preferences = new UserPreferences();
        preferences.setUserId(1);
        UserPreferencesDAO dao = new UserPreferencesDAO();
        assertTrue(dao.savePreferences(preferences));
        assertTrue(dao.savePreferences(preferences));
        assertEquals(preferences.getLandingPage(), dao.getPreferences(1).getLandingPage());
    }

    @Test void failedSettingsBatchRollsBackEarlierWrites() {
        SystemSettingsDAO dao = new SystemSettingsDAO();
        assertTrue(dao.saveValue("first", "original"));
        Map<String, String> values = new LinkedHashMap<>();
        values.put("first", "changed");
        values.put(null, "invalid"); // NOT NULL violation after the first successful write.
        assertThrows(DataAccessException.class, () -> dao.saveValues(values));
        assertEquals("original", dao.getValue("first"));
    }

    @Test void failedQueriesAreNotReportedAsEmptyResultsOrMissingRecords() throws Exception {
        try (Connection connection = DBConnection.getConnection(); Statement sql = connection.createStatement()) {
            sql.execute("RENAME TABLE tasks TO tasks_unavailable");
            try {
                assertThrows(DataAccessException.class, () -> new TaskDAO().getAllTasks());
                assertThrows(DataAccessException.class, () -> new TaskDAO().getTaskById(1));
            } finally {
                sql.execute("RENAME TABLE tasks_unavailable TO tasks");
            }
        }
    }

    @Test void constraintsSurfaceAsDatabaseFailures() {
        Task task = new TaskDAO().getTaskById(1);
        task.setProjectId(99999);
        assertThrows(DataAccessException.class, () -> new TaskDAO().createTask(task));
    }

    @Test void historyFailureRollsBackTheTaskChange() throws Exception {
        try (Connection connection = DBConnection.getConnection(); Statement sql = connection.createStatement()) {
            sql.executeUpdate("UPDATE tasks SET assignee_id=1 WHERE task_id=1");
            sql.execute("RENAME TABLE task_activity TO task_activity_unavailable");
            try {
                User actor = new UserDAO().getUserById(1);
                assertThrows(DataAccessException.class, () -> new TaskDAO().updateStatus(1, "COMPLETED", actor));
                assertEquals("PENDING", new TaskDAO().getTaskById(1).getStatus());
            } finally { sql.execute("RENAME TABLE task_activity_unavailable TO task_activity"); }
        }
    }

    @Test void pooledConnectionsReuseResourcesAndResetUncommittedTransactions() throws Exception {
        java.util.Set<Long> connections = new java.util.HashSet<>();
        for (int i = 0; i < 20; i++) {
            try (Connection connection = DBConnection.getConnection(); Statement sql = connection.createStatement();
                 ResultSet result = sql.executeQuery("SELECT CONNECTION_ID()")) {
                result.next(); connections.add(result.getLong(1));
                assertTrue(connection.getAutoCommit());
            }
        }
        assertTrue(connections.size() < 20, "Borrowed connections should reuse physical database connections");
        try (Connection connection = DBConnection.getConnection(); Statement sql = connection.createStatement()) {
            connection.setAutoCommit(false);
            sql.executeUpdate("UPDATE tasks SET title='Uncommitted' WHERE task_id=1");
        }
        assertEquals("Test task", new TaskDAO().getTaskById(1).getTitle());
        try (Connection connection = DBConnection.getConnection()) { assertTrue(connection.getAutoCommit()); }
    }
}
