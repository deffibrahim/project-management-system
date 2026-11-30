# Verification and deployment configuration

Run `mvn clean verify` with JDK 17. Failsafe starts an embedded Tomcat on an
ephemeral port and exercises the actual authentication, CSRF and database-error
filters over HTTP. It checks redirects, role restrictions, session cookies,
security headers, token validation and sanitized database error responses.
The default HTTP fixture creates a session directly. The MySQL profile additionally
deploys the packaged application, compiles its JSPs and exercises the real login,
logout, dashboard, form validation and task status servlets for all three roles.

For MySQL coverage, create a disposable database named `pms_test` and give a
dedicated test user permission to create, alter, rename and drop its tables.
Set `PMS_DB_URL=jdbc:mysql://localhost:3306/pms_test`, `PMS_DB_USER` and
`PMS_DB_PASSWORD`, then run `mvn -Pmysql-it clean verify`.
The suite refuses other database names. It replaces all six application tables
inside `pms_test`; never put real data there. The schema comes from
`database/schema.sql`. CI runs this profile with an isolated MySQL 8 service.

The persistence tests cover unchanged and missing-row updates, repeated upserts,
constraint failures, failed queries and rollback of a partially written settings
batch. SQL failures now throw `DataAccessException`; absent records still return
null, and updates/deletes return false when no record matches. The first web
filter translates database failures into HTTP 503 with a reference identifier.
Server logs include that reference, SQL state and vendor code, excluding exception
messages that may contain submitted data or connection details.

Application tests also check the documented demo credentials, ownership checks on
board updates, UTF-8 input, escaped form values and preserving data after invalid
submissions. Unit tests cover strict calendar dates and dashboard deadline boundaries.

Keep Connector/J's default `useAffectedRows=false`: update checks use matched
rows so saving an unchanged record succeeds. Connections explicitly requesting
`useAffectedRows=true` are rejected.

Sessions use cookies only, with HttpOnly and Tomcat's SameSite=Lax configuration.
Set `PMS_SECURE_COOKIES=true` for HTTPS deployment; leave it false for local HTTP.
Use a dedicated database account with only the runtime permissions the app needs,
and provide credentials through `PMS_DB_*`. Database schema changes belong to a
separate account. Configure Tomcat's HTTPS connector (or trusted reverse proxy)
so `request.isSecure()` reflects HTTPS; secure requests receive an HSTS header.
The app does not trust forwarded headers by itself.

The CSP restricts framing, base URLs, form targets and objects. Existing JSPs still
contain inline scripts and styles, so this policy does not yet restrict those.
