package com.pms.integration;

import com.pms.dao.TaskDAO;
import com.pms.util.DBConnection;
import org.apache.catalina.startup.Tomcat;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import java.net.*;
import java.net.http.*;
import java.nio.file.Path;
import java.sql.*;
import java.util.Map;
import java.util.regex.*;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;

/** Runs the packaged application, including web.xml, annotated servlets, JDBC and compiled JSPs. */
@EnabledIfSystemProperty(named = "pms.mysql.tests", matches = "true")
class ApplicationIT {
    @TempDir static Path directory;
    static Tomcat server;
    static String base;

    @BeforeAll static void start() throws Exception {
        MySqlPersistenceIT.schema();
        server = new Tomcat();
        server.setBaseDir(directory.toString());
        server.setPort(0);
        server.getConnector();
        server.addWebapp("/pms", Path.of("target/projectmanagementtool-1.0-SNAPSHOT").toAbsolutePath().toString());
        server.start();
        base = "http://localhost:" + server.getConnector().getLocalPort() + "/pms";
        // Initialize only the webapp pool at size 1; the parent persistence fixture keeps its own pool.
        // This catches nested connection borrowing during legacy-password upgrades and task writes.
        String previousPoolSize = System.getProperty("PMS_DB_POOL_SIZE");
        try {
            System.setProperty("PMS_DB_POOL_SIZE", "1");
            assertEquals(302, post(client(), "/login", Map.of("email", "nobody@example.test", "password", "invalid")).statusCode());
        } finally {
            if (previousPoolSize == null) System.clearProperty("PMS_DB_POOL_SIZE");
            else System.setProperty("PMS_DB_POOL_SIZE", previousPoolSize);
        }
    }

    @BeforeEach void seed() throws Exception {
        new MySqlPersistenceIT().reset();
        try (Connection connection = DBConnection.getConnection(); Statement sql = connection.createStatement()) {
            sql.executeUpdate("INSERT INTO users(user_id,name,email,password,role) VALUES (2,'Manager','manager@example.test','legacy','PROJECT_MANAGER'),(3,'Admin','admin@example.test','legacy','ADMIN'),(4,'Other','other@example.test','legacy','TEAM_MEMBER')");
            sql.executeUpdate("UPDATE projects SET manager_id=2 WHERE project_id=1");
            sql.executeUpdate("UPDATE tasks SET assignee_id=1 WHERE task_id=1");
        }
    }

    static HttpClient client() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
    }
    static HttpResponse<String> get(HttpClient client, String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(base + path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
    static HttpResponse<String> post(HttpClient client, String path, Map<String, String> values) throws Exception {
        String body = values.entrySet().stream().map(e -> URLEncoder.encode(e.getKey(), java.nio.charset.StandardCharsets.UTF_8)
                + "=" + URLEncoder.encode(e.getValue(), java.nio.charset.StandardCharsets.UTF_8)).collect(Collectors.joining("&"));
        return client.send(HttpRequest.newBuilder(URI.create(base + path))
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
    static HttpClient login(String email) throws Exception {
        HttpClient client = client();
        assertEquals(302, post(client, "/login", Map.of("email", email, "password", "legacy")).statusCode());
        return client;
    }
    static String token(HttpClient client) throws Exception {
        HttpResponse<String> board = get(client, "/kanban");
        assertEquals(200, board.statusCode(), board.body());
        Matcher token = Pattern.compile("name=\"csrfToken\"\\s+value=\"([^\"]+)\"").matcher(board.body());
        assertTrue(token.find(), "Board must render a session CSRF token");
        return token.group(1);
    }

    @Test void dashboardsAndMainPagesCompileAndRenderForEveryRole() throws Exception {
        for (String role : new String[]{"admin", "manager", "member"}) {
            HttpClient client = login(role + "@example.test");
            String dashboard = "admin".equals(role) ? "admin" : "manager".equals(role) ? "project-manager" : "team-member";
            for (String path : new String[]{"/dashboard/" + dashboard, "/projects", "/projects/view?id=1", "/tasks", "/kanban", "/deadlines", "/settings", "/profile", "/tasks/view?id=1", "/tasks/edit?id=1"}) {
                HttpResponse<String> response = get(client, path);
                assertEquals(200, response.statusCode(), role + " " + path + " " + response.body());
                assertTrue(response.body().contains("workspace.js"), path);
            }
            if (!"member".equals(role)) {
                for (String path : new String[]{"/workload", "/projects/create", "/tasks/create", "/projects/edit?id=1"}) {
                    assertEquals(200, get(client, path).statusCode(), role + " " + path);
                }
            }
        }
    }

    @Test void boardStatusUpdatesPersistAndCannotChangeAnotherMembersTask() throws Exception {
        HttpClient member = login("member@example.test");
        String csrf = token(member);
        assertEquals(403, post(member, "/tasks/status", Map.of("taskId", "1", "status", "COMPLETED")).statusCode());
        assertEquals(302, post(member, "/tasks/status", Map.of("taskId", "1", "status", "IN_PROGRESS", "csrfToken", csrf)).statusCode());
        assertEquals("IN_PROGRESS", new TaskDAO().getTaskById(1).getStatus());
        assertTrue(get(member, "/kanban").body().contains("status updated."));
        HttpClient other = login("other@example.test");
        assertEquals(403, post(other, "/tasks/status", Map.of("taskId", "1", "status", "COMPLETED", "csrfToken", token(other))).statusCode());
        assertEquals("IN_PROGRESS", new TaskDAO().getTaskById(1).getStatus());
    }

    @Test void invalidCalendarDateRendersTheFormAndPreservesEscapedInput() throws Exception {
        HttpClient admin = login("admin@example.test");
        HttpResponse<String> response = post(admin, "/projects/create", Map.of(
                "title", "Café <script>alert(1)</script>", "description", "Keep these notes",
                "startDate", "2026-02-30", "endDate", "2026-03-10", "managerId", "2",
                "status", "PLANNED", "csrfToken", token(admin)));
        assertEquals(400, response.statusCode(), response.body());
        assertTrue(response.body().contains("formFeedback"));
        assertTrue(response.body().contains("Invalid start date"));
        assertTrue(response.body().contains("Café &lt;script&gt;alert(1)&lt;/script&gt;"));
        assertTrue(response.body().contains("Keep these notes"));
        assertEquals(1, new com.pms.dao.ProjectDAO().getAllProjects().size());
    }

    @Test void invalidUpdateRendersEditFormWithoutLosingItsRecordId() throws Exception {
        HttpClient admin = login("admin@example.test");
        HttpResponse<String> response = post(admin, "/projects/update", Map.of(
                "projectId", "1", "title", "", "status", "PLANNED", "csrfToken", token(admin)));
        assertEquals(400, response.statusCode(), response.body());
        assertTrue(response.body().contains("formFeedback"), response.body());
    }

    @Test void projectAndTaskCrudRoundTripThroughRealServlets() throws Exception {
        HttpClient admin = login("admin@example.test");
        String csrf = token(admin);
        assertEquals(302, post(admin, "/projects/create", Map.of("title", "Review project", "description", "Plan",
                "startDate", "2026-11-01", "endDate", "2026-12-20", "managerId", "2", "status", "ACTIVE", "csrfToken", csrf)).statusCode());
        com.pms.dao.ProjectDAO projects = new com.pms.dao.ProjectDAO();
        com.pms.model.Project project = projects.getAllProjects().stream().filter(p -> "Review project".equals(p.getTitle())).findFirst().orElseThrow();
        String projectId = String.valueOf(project.getProjectId());
        assertEquals(302, post(admin, "/projects/update", Map.of("projectId", projectId, "title", "Updated review project",
                "description", "Updated plan", "managerId", "2", "status", "ACTIVE", "csrfToken", csrf)).statusCode());
        assertEquals("Updated review project", projects.getProjectById(project.getProjectId()).getTitle());
        assertEquals(302, post(admin, "/tasks/create", Map.of("projectId", projectId, "title", "Review task", "description", "Implement",
                "assigneeId", "1", "status", "PENDING", "priority", "HIGH", "dueDate", "2026-12-15", "csrfToken", csrf)).statusCode());
        com.pms.model.Task task = new TaskDAO().getAllTasks().stream().filter(t -> "Review task".equals(t.getTitle())).findFirst().orElseThrow();
        String taskId = String.valueOf(task.getTaskId());
        assertEquals(302, post(admin, "/tasks/update", Map.of("taskId", taskId, "projectId", projectId,
                "title", "Updated review task", "description", "Verify", "assigneeId", "1", "status", "COMPLETED",
                "priority", "URGENT", "dueDate", "2026-12-15", "csrfToken", csrf)).statusCode());
        assertEquals("Updated review task", new TaskDAO().getTaskById(task.getTaskId()).getTitle());
        assertEquals(302, post(admin, "/tasks/delete", Map.of("id", taskId, "csrfToken", csrf)).statusCode());
        assertNull(new TaskDAO().getTaskById(task.getTaskId()));
        assertEquals(302, post(admin, "/projects/delete", Map.of("id", projectId, "csrfToken", csrf)).statusCode());
        assertNull(projects.getProjectById(project.getProjectId()));
    }

    @Test void duplicateUserEmailReturnsTheFormWithUsefulFeedback() throws Exception {
        HttpClient admin = login("admin@example.test");
        HttpResponse<String> response = post(admin, "/users/create", Map.of("name", "A new teammate",
                "email", "member@example.test", "password", "validPassword123", "role", "TEAM_MEMBER", "csrfToken", token(admin)));
        assertEquals(409, response.statusCode(), response.body());
        assertTrue(response.body().contains("formFeedback"), response.body());
        assertTrue(response.body().contains("email already exists"));
        assertFalse(response.body().contains("validPassword123"), "Submitted passwords must never be echoed");
    }

    @Test void logoutInvalidatesSessionAndAdminEndpointsRejectMembers() throws Exception {
        HttpClient member = login("member@example.test");
        assertEquals(403, get(member, "/users").statusCode());
        assertEquals(302, post(member, "/logout", Map.of("csrfToken", token(member))).statusCode());
        assertEquals(302, get(member, "/tasks").statusCode());
    }

    @Test void activityShowsTheActorAndNoOpSavesDoNotCreateDuplicates() throws Exception {
        HttpClient member = login("member@example.test");
        Map<String,String> values = Map.of("taskId", "1", "status", "IN_PROGRESS", "csrfToken", token(member));
        assertEquals(302, post(member, "/tasks/status", values).statusCode());
        assertEquals(302, post(member, "/tasks/status", values).statusCode());
        var activity = new com.pms.dao.TaskActivityDAO().recentForTask(1);
        assertEquals(1, activity.size());
        assertEquals("Member", activity.get(0).getActorName());
        assertEquals("STATUS_CHANGED", activity.get(0).getAction());
        String page = get(member, "/tasks/view?id=1").body();
        assertTrue(page.contains("Activity history"));
        assertTrue(page.contains("pending → in progress"));
        HttpClient admin = login("admin@example.test");
        assertEquals(302, post(admin, "/tasks/update", Map.of("taskId","1", "projectId","1", "title","Test task",
                "description","Updated", "assigneeId","4", "status","IN_PROGRESS", "priority","HIGH", "csrfToken",token(admin))).statusCode());
        activity = new com.pms.dao.TaskActivityDAO().recentForTask(1);
        assertTrue(activity.stream().anyMatch(event -> "ASSIGNEE_CHANGED".equals(event.getAction()) && event.getDetail().contains("Member → Other")));
        assertEquals(403, get(member, "/tasks/view?id=1").statusCode(), "Reassignment also restricts access to history");
    }

    @Test void projectOverviewAndTaskFiltersRespectMemberScope() throws Exception {
        try (Connection connection = DBConnection.getConnection(); Statement sql = connection.createStatement()) {
            sql.executeUpdate("INSERT INTO tasks(project_id,title,assignee_id,status,priority,due_date) VALUES(1,'Private other task',4,'PENDING','URGENT','2026-11-29')");
        }
        HttpClient member = login("member@example.test");
        String overview = get(member, "/projects/view?id=1").body();
        assertTrue(overview.contains("Project manager")); assertTrue(overview.contains("Manager"));
        assertFalse(overview.contains("Private other task"));
        String memberTasks = get(member, "/tasks?project=1&assignee=4&sort=priority").body();
        assertFalse(memberTasks.contains("Private other task"));
        assertTrue(memberTasks.contains("Test task"));
        HttpClient admin = login("admin@example.test");
        String filtered = get(admin, "/tasks?project=1&priority=URGENT&assignee=4&sort=due").body();
        assertTrue(filtered.contains("Private other task"));
        assertFalse(filtered.contains("<h3>Test task</h3>"));
        assertEquals(302, get(admin, "/projects/detail?id=1").statusCode());
    }

    @Test void recoveryPagesAreUsefulAndDoNotExposeExceptionDetails() throws Exception {
        HttpClient member = login("member@example.test");
        HttpResponse<String> forbidden = get(member, "/users");
        assertEquals(403, forbidden.statusCode()); assertTrue(forbidden.body().contains("Open task list"));
        HttpResponse<String> missing = get(member, "/tasks/view?id=99999");
        assertEquals(404, missing.statusCode()); assertTrue(missing.body().contains("couldn't find that item"));
        assertFalse(missing.body().contains("Stacktrace"));
        String empty = get(member, "/tasks?q=not-a-real-task").body();
        assertTrue(empty.contains("No tasks match these filters"));
    }

    @Test void documentedDemoCredentialsAuthenticateForAllThreeRoles() throws Exception {
        MySqlPersistenceIT.schema();
        try (Connection connection = DBConnection.getConnection(); Statement sql = connection.createStatement()) {
            String script = java.nio.file.Files.readString(Path.of("database/sample_data.sql")).replaceAll("(?m)^--.*$", "");
            for (String statement : script.split(";")) {
                String trimmed = statement.trim();
                if (!trimmed.isEmpty() && !trimmed.startsWith("USE ")) sql.execute(trimmed);
            }
        }
        for (String[] credentials : new String[][]{{"admin@pms.com", "admin123", "admin"},
                {"manager@pms.com", "manager123", "project-manager"}, {"john@pms.com", "member123", "team-member"}}) {
            HttpResponse<String> response = post(client(), "/login", Map.of("email", credentials[0], "password", credentials[1]));
            assertEquals(302, response.statusCode());
            assertTrue(response.headers().firstValue("Location").orElseThrow().endsWith("/dashboard/" + credentials[2]), credentials[0]);
        }
    }

    @AfterAll static void stop() throws Exception {
        if (server != null) { server.stop(); server.destroy(); }
    }
}
