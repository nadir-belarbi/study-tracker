# How It Works (`HOW_IT_WORKS.md`)

A beginner-friendly guide to how `study-tracker` is wired together, what each database migration does, and how to run and test the project.

---

## 1. Request Flow (From Browser Click to Database and Back)

Every page load or form submit follows the same straightforward path:

```text
Browser
  │  HTTP GET or POST (with session cookie + CSRF token)
  ▼
Spring Security filter chain
  │  Checks login session, CSRF token, and login rate limit (5 tries / 15m)
  ▼
Controller  (src/main/java/dev/nadir/studytracker/web/*)
  │  Validates form input (@Valid), handles redirects and error alerts
  ▼
Service     (src/main/java/dev/nadir/studytracker/service/*)
  │  Runs business rules: exam budget caps, streak math, overlap checks, backup validation
  ▼
Repository  (src/main/java/dev/nadir/studytracker/repository/*)
  │  Executes parameterized SQL via Spring JdbcClient (no string concatenation)
  ▼
Database    (H2 file in ./data/studytracker for Demo Mode, PostgreSQL 16 for Full Mode)
  │
  ▼
Thymeleaf Template (src/main/resources/templates/*.html)
     Renders accessible HTML back to the browser
```

For example, when you submit a daily study log on `/logs`:
1. `SecurityConfig` confirms you are signed in and checks the hidden `_csrf` token.
2. `DailyLogController#saveLog` validates the form bounds (`hoursStudied` 0–16, non-blank text).
3. `DailyLogService#recordLog` asks `DailyLogRepository` which curriculum week owns that date, then inserts or updates that day's row.
4. `DailyLogController` redirects back to `/logs` with a toast message, and `logs.html` displays the updated list and streak.

---

## 2. Database Migrations (Flyway)

Migrations live in `src/main/resources/db/migration/` and run automatically in version order on startup. Every migration uses plain PostgreSQL-compatible SQL:

| File | Purpose |
| :--- | :--- |
| `V1__core_schema.sql` | Creates the 7 core tables (`student_settings`, `phases`, `study_weeks`, `gate_items`, `resources`, `daily_logs`, `daw_exams`), check constraints, foreign keys, and indexes. |
| `V2__seed_daw_study_plan.sql` | Inserts the student profile, 6 core phases, 40 weekly milestones (`2026-01-04` to `2026-10-10`), optional Cloud/GitHub side track, phase gate checklist items, and 17 canonical resources. |
| `V3__shift_plan_dates_to_2027.sql` | Shifts `student_settings` plan/summer dates and every `study_weeks` start/end date forward by 365 days (`2027-01-04` to `2027-10-10`, summer `2027-06-07` to `2027-09-12`) using `date + 365`. |

Never edit an already-applied migration file (`V1`, `V2`, `V3`) because Flyway verifies checksums; always add a new `V4__...sql` file instead.

---

## 3. How to Run

### Demo Mode (Zero Setup, File-Based H2 Persistence)
Requires only JDK 21 (`JAVA_HOME` pointing to Temurin 21). No `.env` or Docker needed:

```bash
# Linux / macOS
./mvnw spring-boot:run

# Windows PowerShell
.\mvnw.cmd spring-boot:run
```

- Open `http://localhost:8080` and click **Demo Mode** sign-in.
- Your logs, exams, edits, and gate checkmarks are persisted on disk in `./data/studytracker.mv.db` (git-ignored) with `WRITE_DELAY=0` so committed writes survive restarts and abrupt stops.

### Full Mode (PostgreSQL 16 via Docker Compose)
```bash
cp .env.example .env
# Optional: set APP_INITIAL_PASSWORD or APP_PASSWORD_HASH, and optional GITHUB_TOKEN
docker compose up --build
```

### Optional `GITHUB_TOKEN`
GitHub allows 60 unauthenticated REST API requests per hour per IP. If you want a higher limit on `/stats` in Live Mode, set `GITHUB_TOKEN` as an environment variable (or inside your git-ignored `.env`). It is only ever sent in the outbound `Authorization: Bearer` header to the GitHub API—never logged, redacted from `toString()`, and never exposed in the UI.

### Backup & Restore
On `/export`, download a JSON backup of your daily logs, DAW exams, and phase gate status (max upload size `1 MiB`). Restoring requires checking the confirmation box, automatically saves a timestamped safety backup of your current data into `./data/backups/pre-restore-*.json` first, and validates every field, type, date, and URL before making any database changes inside a single transaction.

> **Localhost Binding**: By default, the app listens strictly on `127.0.0.1:8080` (`server.address: ${SERVER_ADDRESS:127.0.0.1}` and `127.0.0.1:8080:8080` in `docker-compose.yml`).

---

## 4. How to Run the Tests

```bash
# Full local verification (Checkstyle lint + unit/MockMvc tests + restart test + JaCoCo >= 80% coverage)
./mvnw -B verify

# Windows PowerShell
.\mvnw.cmd -B verify

# With Docker running (enforces real PostgreSQL 16 Testcontainers IT — used in GitHub Actions CI)
./mvnw -B verify -DrequireDocker=true
```

If Docker is not installed locally, `PostgresFlywayContainerIT` logs a clear skip notice; GitHub Actions CI always runs it with `-DrequireDocker=true` against real `postgres:16-alpine`.
