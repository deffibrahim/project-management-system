package com.pms.integration;

import com.pms.dao.DataAccessException;
import com.pms.filter.*;
import com.pms.model.User;
import com.pms.util.SecurityConfiguration;
import jakarta.servlet.http.*;
import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;
import org.apache.tomcat.util.http.Rfc6265CookieProcessor;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Set;
import jakarta.servlet.SessionTrackingMode;
import static org.junit.jupiter.api.Assertions.*;

class HttpSecurityIT {
    @TempDir static Path directory;
    static Tomcat server;
    static String base;
    static final HttpClient CLIENT = HttpClient.newHttpClient();

    @BeforeAll static void start() throws Exception {
        server = new Tomcat();
        server.setBaseDir(directory.toString());
        server.setPort(0);
        server.getConnector();
        Context context = server.addContext("", directory.toString());
        context.setUseHttpOnly(true);
        Rfc6265CookieProcessor cookies = new Rfc6265CookieProcessor();
        cookies.setSameSiteCookies("lax");
        context.setCookieProcessor(cookies);
        context.addApplicationListener(SecurityConfiguration.class.getName());
        context.addServletContainerInitializer((classes, servletContext) ->
                servletContext.setSessionTrackingModes(Set.of(SessionTrackingMode.COOKIE)), Set.of());
        addFilter(context, "errors", new DatabaseErrorFilter());
        addFilter(context, "authentication", new AuthenticationFilter());
        addFilter(context, "csrf", new CsrfFilter());
        Tomcat.addServlet(context, "probe", new HttpServlet() {
            @Override protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
                if ("/index.html".equals(req.getRequestURI())) {
                    // Test fixture only: the real login still requires credentials.
                    User user = new User();
                    user.setUserId(1);
                    user.setRole("TEAM_MEMBER");
                    req.getSession().setAttribute("user", user);
                    resp.getWriter().write("signed in");
                } else if ("/failure".equals(req.getRequestURI())) {
                    throw new DataAccessException(new SQLException("secret SQL and password", "08001", 7));
                } else {
                    resp.getWriter().write(String.valueOf(req.getSession().getAttribute("csrfToken")));
                }
            }
            @Override protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
                resp.getWriter().write("saved");
            }
        });
        context.addServletMappingDecoded("/", "probe");
        server.start();
        base = "http://localhost:" + server.getConnector().getLocalPort();
    }

    static void addFilter(Context context, String name, jakarta.servlet.Filter filter) {
        FilterDef definition = new FilterDef();
        definition.setFilterName(name);
        definition.setFilter(filter);
        context.addFilterDef(definition);
        FilterMap mapping = new FilterMap();
        mapping.setFilterName(name);
        mapping.addURLPattern("/*");
        context.addFilterMap(mapping);
    }

    static HttpResponse<String> get(String path, String cookie) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path));
        if (cookie != null) request.header("Cookie", cookie);
        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    static String signIn() throws Exception {
        HttpResponse<String> response = get("/index.html", null);
        String cookie = response.headers().firstValue("Set-Cookie").orElseThrow();
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("SameSite=Lax"));
        if (Boolean.parseBoolean(System.getenv("PMS_SECURE_COOKIES"))) assertTrue(cookie.contains("Secure"));
        return cookie.split(";", 2)[0];
    }

    @Test void anonymousRequestsRedirectAndReceiveSecurityHeaders() throws Exception {
        HttpResponse<String> response = get("/tasks", null);
        assertEquals(302, response.statusCode());
        assertTrue(response.headers().firstValue("Location").orElseThrow().endsWith("/index.html"));
        assertEquals("nosniff", response.headers().firstValue("X-Content-Type-Options").orElseThrow());
        assertTrue(response.headers().firstValue("Content-Security-Policy").orElseThrow().contains("form-action 'self'"));
        assertFalse(response.headers().firstValue("Location").orElseThrow().contains("jsessionid"));
    }

    @Test void memberCannotOpenAdminResources() throws Exception {
        assertEquals(403, get("/users", signIn()).statusCode());
    }

    @Test void postRequiresCorrectSessionToken() throws Exception {
        String cookie = signIn();
        String token = get("/tasks", cookie).body();
        for (String body : new String[]{"", "csrfToken=wrong", "csrfToken=" + token}) {
            HttpResponse<String> response = CLIENT.send(HttpRequest.newBuilder(URI.create(base + "/tasks"))
                    .header("Cookie", cookie).header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(body.endsWith(token) ? 200 : 403, response.statusCode());
        }
    }

    @Test void databaseFailureReturnsSanitizedServiceUnavailable() throws Exception {
        HttpResponse<String> response = get("/failure", signIn());
        assertEquals(503, response.statusCode());
        assertTrue(response.body().contains("Reference:"));
        assertFalse(response.body().contains("secret"));
        assertEquals("no-store", response.headers().firstValue("Cache-Control").orElseThrow());
    }

    @AfterAll static void stop() throws Exception {
        if (server != null) { server.stop(); server.destroy(); }
    }
}
