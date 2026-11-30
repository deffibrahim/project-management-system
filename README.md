<h1 align="center">Project Management System</h1>

<p align="center">
  A web app to manage projects and tasks in a team, with separate dashboards for admin, project manager and team member.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-17-orange" alt="Java 17">
  <img src="https://img.shields.io/badge/Jakarta%20Servlet-5.0-blue" alt="Jakarta Servlet 5.0">
  <img src="https://img.shields.io/badge/Tomcat-10.1-yellow" alt="Tomcat 10.1">
  <img src="https://img.shields.io/badge/MySQL-8-4479A1" alt="MySQL">
  <img src="https://img.shields.io/badge/Maven-build-C71A36" alt="Maven">
  <img src="https://img.shields.io/badge/Status-Review%202-green" alt="Review 2">
</p>

---

## Contents

- [About](#about)
- [Screenshots](#screenshots)
- [Features](#features)
- [Tech stack](#tech-stack)
- [Folder structure](#folder-structure)
- [Database](#database)
- [How to run](#how-to-run)
- [Test logins](#test-logins)
- [Planned for later](#planned-for-later)

## About

Most small teams keep track of their work in chats and sheets, and things get lost. This project puts it all in one place. Admins set up users and projects, project managers break projects into tasks and give them to people, and team members update their tasks as they work.

It is built with Java servlets and JSP on the backend, MySQL for the data, and runs on Tomcat. This repo is the **Review 2** version.

## Review 2 demonstration

The work is organized around the supplied 17-mark scheme:

| Assessment | What to demonstrate | Where to explain it |
|---|---|---|
| Servlet Implementation — 10 marks | Login/logout, role dashboards, project and task CRUD, status updates, comments, validation and ownership checks | `controller/`, `filter/`, `TaskAccess`, and the request flow below |
| Code Quality & Execution — 5 marks | Separate models/DAOs/views, prepared SQL, validated write results, atomic settings, safe error handling, repeatable build and tests | `dao/`, `util/`, `service/`, `pom.xml`, and the CI workflow |
| Innovation / Extra Effort — 2 marks | Interactive Kanban with search, live deadline alerts, completion ring, workload board, preferences and accessible mobile navigation | `/kanban`, `/deadlines`, role dashboards, `/workload`, and shared workspace CSS/JS |

The responsive interface uses a shared warm palette with readable form controls,
keyboard focus, a skip link, mobile navigation focus management, reduced-motion
support and light/dark themes. Forms retain non-password input after validation
errors, show character counts and prevent repeated submissions. Dashboard numbers
come from the signed-in user's permitted task records.

### Request flow

```mermaid
flowchart LR
    Browser --> Filters[Authentication and CSRF filters]
    Filters --> Servlet[Servlet: validation and authorization]
    Servlet --> DAO[DAO: prepared JDBC statements]
    DAO --> DB[(MySQL)]
    DB --> DAO
    DAO --> Servlet
    Servlet --> JSP[JSP: escaped HTML and shared UI]
    JSP --> Browser
```

Servlets use GET for page loading and POST for changes. Successful changes redirect
to a page, preventing a refresh from repeating the POST. Failed create/edit forms
render with feedback and preserved entries. The status servlet changes only the
status field and checks ownership again inside the SQL write.

### Suggested demonstration order

1. Log in as an admin and explain the live dashboard summary and database counts.
2. Create a project and a task; show what happens with an invalid date or missing title.
3. Log in as the assigned member, find the task on the board, change its status and comment.
4. Show that another member cannot update that task or open admin user management.
5. Show deadline groups, workload, theme controls and the navigation on a narrow screen.
6. Run `mvn -Pmysql-it clean verify` against the disposable test database and show the reports.

## Screenshots

Put the images in `docs/screenshots/` with the file names below.

<table>
  <tr>
    <td align="center"><b>Login</b><br><img src="docs/screenshots/login.png" alt="Login page"></td>
    <td align="center"><b>Admin dashboard</b><br><img src="docs/screenshots/admin-dashboard.png" alt="Admin dashboard"></td>
  </tr>
  <tr>
    <td align="center"><b>Project manager dashboard</b><br><img src="docs/screenshots/project-manager.png" alt="Project manager dashboard"></td>
    <td align="center"><b>Team member dashboard</b><br><img src="docs/screenshots/team-member.png" alt="Team member dashboard"></td>
  </tr>
  <tr>
    <td align="center"><b>Kanban board</b><br><img src="docs/screenshots/kanban.png" alt="Kanban board"></td>
    <td align="center"><b>Due-date alerts</b><br><img src="docs/screenshots/deadlines.png" alt="Due-date alerts"></td>
  </tr>
  <tr>
    <td align="center"><b>Workload</b><br><img src="docs/screenshots/workload.png" alt="Workload page"></td>
    <td></td>
  </tr>
</table>

## Features

| Role | What they can do |
|---|---|
| Admin | Add, edit and delete users, projects, tasks and system settings. Sees overall numbers on the dashboard |
| Project manager | Manages their own projects, creates tasks, assigns them and checks each person's workload |
| Team member | Sees assigned tasks, updates the status (pending, in progress, completed) and comments on tasks |

Other things:
- Login and logout with sessions
- Task priority (low to urgent), due dates and assignee
- **Kanban board** (`/kanban`): searchable task columns with status updates. Each role sees and updates only the tasks it is allowed to access
- **Due-date alerts** (`/deadlines`): overdue tasks, tasks due in the next 3 days, and open tasks with no due date, calculated live from the task records
- Workload page showing how many open tasks each person has
- Profile page and personal preferences (landing page, hide completed tasks)
- Dark and light theme, using the same toggle button on every page

**Security**
- Passwords are hashed with jBCrypt
- CSRF token check on every form that changes data (logout is a POST form too)
- A filter sends you back to login if you open a dashboard page without signing in
- Project and task pages check ownership or assignment before showing or changing anything
- PreparedStatements in all DAO classes, so no SQL injection
- Output is escaped to stop XSS
- The password hash is never kept in the session
- The database login comes from environment variables and is not written in the code

## Tech stack

| Part | Used |
|---|---|
| Language | Java 17 |
| Web | Jakarta Servlet 5, JSP, HTML, CSS, JavaScript |
| Server | Apache Tomcat 10.1 |
| Database | MySQL (XAMPP), JDBC |
| Security | jBCrypt |
| Build tool | Maven |

## Folder structure

```
projectmanagementtool
├── database          schema.sql, sample_data.sql and the migration files
├── src/main/java/com/pms
│   ├── controller    servlets
│   ├── dao           database code
│   ├── model         User, Project, Task, Comment...
│   ├── filter        login check and CSRF check
│   ├── service       CrudService, HeartbeatService
│   └── util          DBConnection, PasswordUtil, HtmlUtil...
├── src/main/webapp   login page, css and the JSP pages in dashboard/
├── docs/screenshots  images used in this README
├── start-pms.bat     starts everything on Windows
├── stop-pms.bat      stops it
└── pom.xml
```

## Database

There are 6 tables: `users`, `projects`, `tasks`, `system_settings`, `task_comments` and `user_preferences`.

- a project has a manager (a user)
- a task belongs to a project and can be assigned to a user
- comments belong to a task and to the user who wrote them
- every user has one row of preferences

The full script is in [`database/schema.sql`](database/schema.sql).

```mermaid
erDiagram
    USERS o|--o{ PROJECTS : manages
    PROJECTS ||--o{ TASKS : contains
    USERS o|--o{ TASKS : assigned
    TASKS ||--o{ TASK_COMMENTS : discussion
    USERS o|--o{ TASK_COMMENTS : writes
    USERS ||--o| USER_PREFERENCES : configures
    USERS {
        int user_id PK
        string email UK
        string password
        string role
    }
    PROJECTS {
        int project_id PK
        int manager_id FK
        string status
    }
    TASKS {
        int task_id PK
        int project_id FK
        int assignee_id FK
        string status
        string priority
        date due_date
    }
    TASK_COMMENTS {
        int comment_id PK
        int task_id FK
        int user_id FK
        string body
    }
    USER_PREFERENCES {
        int user_id PK,FK
        string landing_page
        boolean hide_completed
    }
    SYSTEM_SETTINGS {
        int setting_id PK
        string setting_name UK
        string setting_value
    }
```

Foreign keys preserve these relationships: deleting a project cascades to its
tasks and comments; deleting a user clears manager/assignee/comment-author links
and removes that user's preferences. The application requires reassignment before
deleting users with managed projects or assigned tasks. Role, status and priority
checks restrict allowed database values; emails and setting names are unique.

## How to run

**You need:** JDK 17, Tomcat 10.1 (Tomcat 9 will not work because of the jakarta packages), XAMPP for MySQL, and Maven (IntelliJ already has one inside).

### Easy way (Windows)

1. Open `start-pms.bat` and check that the Tomcat and XAMPP paths at the top match your computer.
2. Double click it.

It starts MySQL, creates the database if it is missing, applies missing Review 2
tables/columns, builds the project, puts it in Tomcat and opens the browser. A failed
build stops deployment. Use `stop-pms.bat` to shut it down.

### Manual way

1. Start MySQL from the XAMPP control panel.
2. Run `database/schema.sql` and then `database/sample_data.sql`.
3. Run `mvn clean package`.
4. Copy `target/projectmanagementtool-1.0-SNAPSHOT.war` into Tomcat's `webapps` folder and rename it to `projectmanagementtool.war`.
5. Start Tomcat and open http://localhost:8080/projectmanagementtool/

### Database settings

By default the app connects to `jdbc:mysql://localhost:3306/pms_db` as `root` with no password, which is what XAMPP gives you. If yours is different, set these environment variables before starting Tomcat:

`PMS_DB_URL`, `PMS_DB_USER`, `PMS_DB_PASSWORD`

## Test logins

| Role | Email | Password |
|---|---|---|
| Admin | admin@pms.com | admin123 |
| Project manager | manager@pms.com | manager123 |
| Team member | john@pms.com | member123 |
| Team member | sarah@pms.com | member123 |

See [testing and security configuration](docs/testing-and-security.md) for automated
HTTP/MySQL integration tests, database error handling, and HTTPS deployment settings.

## Planned for later

- Historical trend charts (the dashboards currently show live completion and deadline counts)
- File attachments on tasks
- Activity log
