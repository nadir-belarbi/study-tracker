# Changelog

All notable changes to `study-tracker` are documented in this file.

## [1.0.3] - 2026-12-30

### Security & Safety Hardening
- **Localhost-Only Default Binding**: Configured `server.address: ${SERVER_ADDRESS:127.0.0.1}` in `application.yml` so native local / Zero-Key Demo runs never expose external LAN interfaces by default. Inside Docker (`Dockerfile` and `docker-compose.yml`), `SERVER_ADDRESS=0.0.0.0` is set for the container only while the host port remains bound strictly to `127.0.0.1:8080:8080`.
- **`POST /export/restore` Accidental-Click Guard & Pre-Restore Backup**:
  - Require explicit `confirmReplace=true` confirmation checkbox (enforced in `export.html` + CSP-clean `app.js` confirmation dialog and server-side in `ExportController`, returning HTTP `400` when unconfirmed).
  - Automatically save a timestamped JSON snapshot of existing data (`pre-restore-<UTC-timestamp>-<id>.json`) to `${APP_BACKUP_DIR:./data/backups}` before every valid restore; if writing the safety backup fails, the restore aborts before modifying any database rows.
  - Pre-created `/app/data/backups` owned by `appuser:appgroup` in `Dockerfile` and mounted persistent named volume `app_backups:/app/data/backups` in `docker-compose.yml` so container pre-restore backups survive container recreation.
  - Added tests verifying CSRF `403` rejection, unconfirmed `400` rejection, automatic pre-restore backup creation & recovery, `127.0.0.1` server binding, and a GitHub Actions CI Docker Compose smoke test (host curl, real multipart restore, container recreation backup check).
- **Test Isolation Fix**: Updated `PersistenceAcrossRestartTest` to pass `--spring.datasource.url` via CLI arguments so test runs strictly target `@TempDir` and never write to `./data/studytracker.mv.db`.

### Migration Note (`./.data/studytracker` → `./data/studytracker`)
- `v1.0.2` moved the default Demo Mode H2 file path from `./.data/studytracker` to `./data/studytracker`. If you have an existing `./.data/studytracker.mv.db` from `<= v1.0.1`, stop the app, back up and copy `./.data/studytracker.mv.db` to `./data/studytracker.mv.db` without deleting `./.data/studytracker.mv.db`:
  ```bash
  mkdir -p data/backups
  cp .data/studytracker.mv.db data/backups/dot-data-studytracker-backup.mv.db
  cp .data/studytracker.mv.db data/studytracker.mv.db
  ```

## [1.0.2] - 2026-12-28

### Added
- Immediate crash-safe H2 persistence in Demo Mode using git-ignored `./data/studytracker` with `WRITE_DELAY=0` (fixes the H2 async flush crash window caught during live restart testing).
- `PersistenceAcrossRestartTest` proving daily logs, DAW exams, and gate status/evidence persist across full app shutdown and restart on file-based H2.
- Optional `GITHUB_TOKEN` environment variable (`app.github.token`, redacted in `AppProperties.Github#toString()` and never exposed in UI or logs) sent as `Authorization: Bearer` to raise GitHub API rate limits in Live Mode.
- Portable JSON backup and restore for daily logs, DAW exams, and phase gate status (`GET /export/backup.json`, `POST /export/restore`, UI on `/export`) with strict JSON schema/type validation, `http/https` URL policy checks, 1 MiB size limit, atomic transactional restore, and full test coverage (valid, malformed, wrong types, duplicate dates, unsafe URL, oversized).
- Beginner-friendly [docs/HOW_IT_WORKS.md](docs/HOW_IT_WORKS.md) covering request flow, migrations `V1`–`V3`, running Demo vs Full mode, and running tests.

### Changed
- Disabled the scheduled cron trigger in `.github/workflows/weekly-report.yml` until a real `DB_URL` secret is configured; manual `workflow_dispatch` runs remain active.
- Updated `WeeklyReviewService` pre-plan verdict wording to `ON TRACK · PLAN NOT STARTED YET` when `today` is before the plan start date.
- Expanded `docs/SECURITY.md` with plain-language paragraphs explaining each `.trivyignore` CVE (`CVE-2026-59282`, `CVE-2026-47889`, `CVE-2026-47884`, `CVE-2026-47890`, `CVE-2026-59313`), why it does not apply here, and what would change that.
- Updated `.gitignore` to ignore `data/` (keeping `.data/` ignored as well), updated `.env.example` and `docker-compose.yml` for optional `GITHUB_TOKEN`, and bumped `pom.xml` version to `1.0.2`.

## [1.0.1] - 2026-12-28

### Added
- Flyway migration `V3__shift_plan_dates_to_2027.sql` (plain PostgreSQL-compatible `date + integer` arithmetic) moving every seeded `student_settings` and `study_weeks` plan date forward one calendar year (`2027-01-04` to `2027-10-10`, summer window `2027-06-07` to `2027-09-12`).
- Editable `startDate` and `endDate` fields inside the Edit Week dialog on `/plan` with server-side validation enforcing `endDate > startDate` and rejecting overlapping week date ranges (HTTP `400` with an inline alert banner on `/plan`).
- Regression tests covering:
  - V3 2027 plan dates on both H2 and PostgreSQL 16 Testcontainers IT.
  - Week date editing validation (same-day, reversed, boundary overlap, missing week ID).
  - Weekly review `ON TRACK` / `BEHIND` verdict accuracy for dates **before**, **during**, and **after** the 40-week plan.

### Changed
- Updated default `examDate` input value in `exams.html` from `2026-02-18` to `2027-02-18`.
- Updated existing integration tests to reference the shifted 2027 plan dates.
- Bumped project version in `pom.xml` from `1.0.0` to `1.0.1`.

## [1.0.0] - 2026-12-27

### Added
- Initial production release of the DAW & Backend Engineering Study Tracker covering Milestones M1–M8:
  - 40-week editable curriculum plan (`V1` schema + `V2` seed).
  - Daily study log and consecutive streak engine.
  - DAW exam protocol (`2.00h` 10-day pre-exam cap + 7-day post-exam buffer) and weekly review verdict engine.
  - Phase gate checklists, `http/https`-validated evidence links, and resource tracker.
  - Server-rendered SVG analytics charts, 28-week consistency heatmap, and cached public GitHub commit stats with Demo/Live toggle.
  - Weekly Markdown report exporter (`/export`, CLI runner, and scheduled GitHub Action).
  - Hardened single-user BCrypt-12 auth, sliding-window login rate limiting (`429`), CSRF, strict CSP, Checkstyle, JaCoCo >= 80% gate, Dockerfile + `docker-compose.yml`, and Trivy scan in CI.
