# Changelog

All notable changes to `study-tracker` are documented in this file.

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
