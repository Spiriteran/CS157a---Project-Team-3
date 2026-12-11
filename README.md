# City Recreational Spaces Navigator

CS157A Team 3. Java Servlets and JSP on Tomcat 11, with MySQL 8.

## Requirements
- JDK 17 or newer
- Maven 3.9 or newer
- Apache Tomcat 11 (Jakarta Servlet 6.1). Tomcat 9 will not run this application.
- MySQL 8, and MySQL Workbench to inspect it

## 1. Load the database
**This drops and recreates every table in `city_recreation`.** In Workbench, open `schema.sql` and run the whole script, or from a terminal:

```bash
mysql -u root -p < schema.sql
```

The script also loads the sample data.

## 2. Configure
Set these in the environment Tomcat starts with, for example in `$CATALINA_BASE/bin/setenv.sh`. Do not commit that file.

| Variable | Meaning | Default |
|---|---|---|
| `DB_URL` | JDBC URL | `jdbc:mysql://localhost:3306/city_recreation?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` |
| `DB_USER` | database user | `root` |
| `DB_PASSWORD` | database password | empty |
| `IMAGE_DIR` | folder for uploaded images, outside the web application | `~/cs157a-images` |
| `DB_REQUIRE_EXPLICIT` | `1` refuses to start a connection unless `DB_URL` and `DB_USER` are set | off |

## 3. Build and deploy

```bash
mvn clean package
```

Copy `target/spaces-navigator.war` into Tomcat's `webapps/` folder, start Tomcat, and open `http://localhost:8080/spaces-navigator/`.

## Sample accounts
The sign-in page has buttons that fill in the seeded accounts (general user, reservation user, administrator). Verification and two-factor codes are simulated and shown on screen. Payment details are placeholders such as `VISA-4242`; nothing is charged.

## Layout
| Path | Contents |
|---|---|
| `src/main/java/com/cityrecreation/controller` | servlets (pages and JSON routes) |
| `src/main/java/com/cityrecreation/sql` | the application's SQL, grouped by domain |
| `src/main/webapp/WEB-INF/jsp` | JSP views |
| `src/main/webapp/js`, `css` | page scripts and styles |
| `schema.sql` | tables, constraints and sample data |
| `functional_requirements.sql`, `general_user_functional_requirements.sql` | guest and general user statements to run in Workbench |
| `reservation_user_functional_requirements.sql`, `admin_user_functional_requirements.sql` | reservation user and administrator statements; load `schema.sql` before each |
| `e2e/` | browser tests (see `e2e/README.md`) |
| `sql/team/received/`, `audit/` | SQL batches as supplied, and tools for them |
| `docs/` | documentation |

## Documentation
- [Requirements and roles](docs/REQUIREMENTS.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Database, ERD and schemas](docs/DATABASE.md)
- [Status and testing](docs/TESTING.md)

## Tests
`e2e/README.md` describes the browser suite. Run data-changing tests only against a scratch database.

## Notes

- AI agent sessions were used for application code, tests and documents. SQL authorship records are in `audit/`.
- No formal meeting minutes were kept; the team coordinated through Discord and informal in-person discussions.
