# Engineering Build & Verification Log (`DAILY_LOG.md`)

> **Verification Transparency Rule**: Because the local Windows authoring workstation does not have `docker` or `psql` installed (and has JDK 26 installed system-wide), all builds use a workspace-local **Eclipse Temurin JDK 21** toolchain via `./mvnw`. This log states explicitly what was verified **locally on H2 (`MODE=PostgreSQL`)** versus what was verified **in GitHub Actions CI on real PostgreSQL 16 (`postgres:16-alpine` via Testcontainers 1.21.4) and Docker/Trivy 0.77.0**.

---

## Verification Matrix (Local vs GitHub Actions CI)

| Verification Layer | Verified Locally (Windows + Temurin JDK 21) | Verified in GitHub Actions CI (`ubuntu-latest`) |
| :--- | :--- | :--- |
| **Java 21 Compilation & Checkstyle Lint** | Yes (`./mvnw -B verify`, 0 Checkstyle violations) | Yes (`./mvnw -B verify -DrequireDocker=true`) |
| **Unit & MockMvc Web/Security Tests** | Yes (H2 `MODE=PostgreSQL`, ~95% JaCoCo line coverage) | Yes |
| **Live Packaged JAR HTTP & Browser UI** | Yes (Live Tomcat boot, HTTP probes, live GitHub REST API query, headless/webview browser walkthrough & screenshots) | N/A (Covered by MockMvc + container build) |
| **PostgreSQL 16 Flyway Migrations (`V1`, `V2`, `V3`) & SQL Queries** | **No** (Docker absent locally; `DockerAvailableCondition` logs clear skip message) | **Yes** (`PostgresFlywayContainerIT` runs against real `postgres:16-alpine` with `-DrequireDocker=true` on every PR) |
| **Multi-Stage `Dockerfile` Build & Trivy `0.77.0` CVE Scan** | **No** (Docker absent locally) | **Yes** (`docker build` + `ghcr.io/aquasecurity/trivy:0.77.0 --exit-code 1` on every PR) |
| **Scheduled Weekly Markdown Report Workflow** | Yes (Headless CLI `--export.output=reports/WEEKLY_REPORT.md` executed locally) | **Yes** (`weekly-report.yml` triggered and verified on GitHub Actions) |

---

## Milestone Delivery Chronicle (2026-12-27)

- **Bootstrap & `SPEC.md`**:
  - Authored `SPEC.md` as root commit (`0b63f69`), created public repository `nadir-belarbi/study-tracker`, configured `nadir-belarbi` noreply Git identity, and installed workspace-local Temurin JDK `21.0.13.1+2-LTS`.
- **M1 — Skeleton, CI, Docker, Flyway & Hardened Auth (`PR #1` -> `v0.1.0`)**:
  - Built `V1__core_schema.sql`, BCrypt-12 auth, Zero-Key Demo Mode, sliding-window login rate limiter (`429`), strict CSP, Checkstyle, JaCoCo >= 80% gate, `Dockerfile`, `docker-compose.yml`, and `.github/workflows/ci.yml`.
  - Remediated two real CI findings caught by our strict gates: upgraded Testcontainers to `1.21.4` for Docker Engine API `1.44` negotiation, and upgraded Spring Boot to `3.5.16` (Tomcat `10.1.63`, Jackson `2.21.10`, pgjdbc `42.7.15`) to clear Trivy `0.77.0` HIGH/CRITICAL CVEs.
- **M2 — 40-Week DAW Plan Seed & Editable Plan View (`PR #2` -> `v0.2.0`)**:
  - Added `V2__seed_daw_study_plan.sql` (6 core phases, 40 exact Sunday–Saturday weeks `Jan 4 – Oct 10`, optional Cloud/GitHub side track, 24 gate items, 17 canonical resources) using identity-safe subqueries verified on PostgreSQL 16 in CI.
  - Shipped `/plan` with native `<dialog>` editors for phases, weeks, and student capacity budgets.
- **M3 — Daily Study Log & Consecutive Streak Engine (`PR #3` -> `v0.3.0`)**:
  - Shipped `/logs`, `DailyLogRepository` (same-day upsert + automatic week resolution), and `StreakCalculator` (yesterday grace window + `0h` blocker exclusion).
- **M4 — Weekly Review Verdict & DAW Exam Protocol (`PR #4` -> `v0.4.0`)**:
  - Shipped `/exams`, `ExamProtocolEngine` (`[examDate - 10d, examDate]` -> `2.00h` review cap; `[examDate + 1d, examDate + 7d]` -> `BUFFER` week, with `EXAM_PREP` precedence on overlapping exams), and `/review` slippage/verdict guidance.
- **M5 — Phase Gate Checklists & Resource Tracker (`PR #5` -> `v0.5.0`)**:
  - Shipped `UrlPolicyValidator` (`http/https` allowlist blocking `javascript:`/`data:` XSS), `/gates` checklist & evidence sign-off, and filterable `/resources` tracker.
- **M6 — Analytics Charts, Consistency Heatmap & GitHub Commits (`PR #6` -> `v0.6.0`)**:
  - Verified live GitHub REST API schemas against `@nadir-belarbi`, implemented `GithubActivityClient` with 15m TTL caching and Demo/Live mode separation, and shipped CSP-clean SVG charts on `/stats`.
- **M7 — Weekly Markdown Report Exporter & Scheduled Workflow (`PR #7` -> `v0.7.0`)**:
  - Shipped `MarkdownReportService`, `/export` preview + `.md` download, headless `ReportExportRunner`, initial `reports/WEEKLY_REPORT.md`, and `.github/workflows/weekly-report.yml`.
- **M8 — Security Audit, Live Browser Verification, Screenshots, Docs & `v1.0.0` (`PR #8` -> `v1.0.0`)**:
  - Expanded `PostgresFlywayContainerIT` to exercise full multi-service CRUD on PostgreSQL 16, removed unused `PlanRepository#findWeekById`, captured real live browser screenshots, ran adversarial security/code audit, completed documentation, and tagged `v1.0.0`.

## Patch Release Chronicle (2026-12-28)

- **`v1.0.1` — 2027 Plan Date Shift, Editable Week Dates & Verdict Timing Test**:
  - Added `V3__shift_plan_dates_to_2027.sql` using plain PostgreSQL-compatible `date + 365` updates to move `student_settings` and all 40 `study_weeks` forward one year (`2027-01-04` to `2027-10-10`, summer `2027-06-07` to `2027-09-12`).
  - Made week `startDate` and `endDate` editable in `/plan` with strict validation (`endDate` strictly after `startDate` and zero inclusive overlap with any other week), rendering inline HTTP `400` validation errors on `/plan`.
  - Updated `exams.html` default date (`2027-02-18`) and updated integration tests to target the 2027 schedule.
  - Added `WeeklyReviewAndExamControllerTest#computesBehindAndOnTrackCorrectlyBeforeDuringAndAfterPlan` using fixed `Clock`s to prove `ON TRACK` / `BEHIND` verdicts before (`2026-12-28`), during (`2027-01-20`), and after (`2027-10-20`) the plan.
  - Added `CHANGELOG.md` and bumped `pom.xml` version to `1.0.1`.
- **`v1.0.2` — Durable File-H2 Default, Optional `GITHUB_TOKEN`, JSON Backup/Restore & Beginner Docs**:
  - Moved default Demo Mode H2 database from `./.data/studytracker` to git-ignored `./data/studytracker` and added `;WRITE_DELAY=0` after live restart testing revealed H2's default async flush buffer could drop writes on abrupt process kill.
  - Disabled the `schedule` cron in `.github/workflows/weekly-report.yml` until `secrets.DB_URL` is configured; kept `workflow_dispatch`.
  - Added optional `GITHUB_TOKEN` support in `AppProperties`/`GithubActivityClient` (redacted `toString()`, never logged or shown in UI).
  - Added atomic, strictly validated JSON backup & restore (`BackupService`, `/export/backup.json`, `/export/restore`, 1 MiB limit, strict type/URL checks).
  - Clarified pre-plan verdict text to `ON TRACK · PLAN NOT STARTED YET`.
  - Expanded `docs/SECURITY.md` with per-CVE `.trivyignore` explanations and added `docs/HOW_IT_WORKS.md`.
  - Added `PersistenceAcrossRestartTest` and `BackupServiceAndControllerTest`, plus `GITHUB_TOKEN` header/redaction tests.
- **`v1.0.3` — Localhost-Only Binding, Restore Confirmation Guard, Automatic Pre-Restore Backup & Docker Compose CI Verification (`PR #12` -> `v1.0.3`)**:
  - Defaulted `server.address` to `127.0.0.1` in `application.yml` (verified via `PersistenceAcrossRestartTest#bindsEmbeddedServerStrictlyToLocalhostByDefault` and live `Get-NetTCPConnection`); set container-only `SERVER_ADDRESS=0.0.0.0` in `Dockerfile`/`docker-compose.yml` while keeping host mapping `127.0.0.1:8080:8080`.
  - Added two-layer accidental-click protection on `POST /export/restore` (required `confirmReplace=true` checkbox + `app.js` confirm dialog + server-side HTTP `400` check) and automatic timestamped pre-restore JSON safety backup to `${APP_BACKUP_DIR:./data/backups}`.
  - Mounted persistent `app_backups:/app/data/backups` volume owned by `appuser:appgroup` and added CI `docker compose up` + host curl + real multipart restore + container-recreation backup survival check.
  - Fixed `PersistenceAcrossRestartTest` CLI arg precedence so test runs never touch `./data/studytracker.mv.db`, verified real browser E2E restore flow on a temporary database, updated `CHANGELOG.md`, and bumped `pom.xml` to `1.0.3`.
