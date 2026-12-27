# SPEC.md — DAW & Backend Engineering Study Tracker (`study-tracker`)

> **Single Source of Truth** — Authoritative product, domain, architecture, security, verification, and milestone specification for `nadir-belarbi/study-tracker`.

---

## 1. Student Profile & Domain Rules

- **User**: 1st-year DAW (*Desarrollo de Aplicaciones Web*) student in Madrid, Spain (graduating June 2028).
- **Target Outcome**: Strong software engineering internship followed by a junior backend/web engineering role.
- **Weekly Capacity Budgets**:
  - **Term budget**: `8.0` hours/week (default outside summer window).
  - **Summer budget**: `13.5` hours/week default (configurable `12.0–15.0` hours/week; default summer window: `Jun 7 – Sep 12`, Phases 4–5).
- **Strict Priority Hierarchy** (enforced in UI alerts & weekly verdict):
  1. DAW exams
  2. Spanish classes
  3. Self-paced study plan
  4. Hackathons (summer only)
- **DAW Exam Protocol (Automatic Budget Adjustment)**:
  - **Exam Prep Window (`[exam_date - 10 days, exam_date]` inclusive)**: Any study week overlapping this 11-day window automatically drops its target study budget to **`2.0` hours/week (review only)** (`EXAM_PREP` mode).
  - **Post-Exam Buffer Window (`[exam_date + 1 day, exam_date + 7 days]` inclusive)**: Marked automatically as **`BUFFER` week** (recovery/catch-up buffer; excluded from "behind" penalties unless exam prep overlaps a subsequent exam, where `EXAM_PREP` takes precedence).
- **Slippage & Scope Rule**:
  - Expected realistic slippage over the 40-week plan: **3–4 weeks**.
  - Recovery rule when behind: **Cut project feature scope, never DAW exam/class time.**

---

## 2. Seeded 40-Week Curriculum (`2026-01-04` – `2026-10-10`, Fully Editable)

| Phase | Weeks | Date Window | Focus | Phase Gate | Seeded Resources |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **1. Foundations** | Weeks 1–8 | Jan 4 – Feb 28 | Java, Git, Linux CLI, SQL | Small web app with database, tests, CI green, live URL | mooc.fi Java Programming, Exercism Java, CS50x, Pro Git, OverTheWire Bandit, pgexercises.com |
| **2. Backend Core** | Weeks 9–16 | Mar 1 – Apr 25 | Spring Boot API, auth, Docker, CI | API with login, tenant isolation, Docker | Spring Boot guides, NeetCode easy list |
| **3. Web Security** | Weeks 17–22 | Apr 26 – Jun 6 | Web security & hardening | ~20 PortSwigger labs, write-up #1, fixes added to the API | PortSwigger Web Security Academy, OWASP Cheat Sheets |
| **4. Applied LLM & RAG** | Weeks 23–29 | Jun 7 – Jul 25 *(Summer)* | LLM APIs, RAG, evals | RAG project with 50-query eval set + leak test, write-up #2 | Hugging Face LLM Course, pgvector docs |
| **5. Agents & Policy** | Weeks 30–36 | Jul 26 – Sep 12 *(Summer)* | Agents, policy gate, MCP auth | Agent that blocks out-of-policy calls, with tests | LangGraph docs, MCP spec |
| **6. Package & Apply** | Weeks 37–40 | Sep 13 – Oct 10 | Portfolio, write-ups, outreach | 3 pinned repos, 3 write-ups, 10–15 targeted messages | Portfolio & Application Outreach Checklist |
| **Side Track (Optional)** | Flexible | Never above DAW | Cloud & GitHub credentials | Optional badges/certs (excluded from slippage penalties) | AWS Cloud Practitioner (AWS Student Rewards), GitHub Foundations (free voucher only) |

---

## 3. Architecture & Stack

- **Runtime & Build**: Java 21 (Eclipse Temurin 21, enforced via `maven.compiler.release=21` and Maven Wrapper `./mvnw`).
- **Backend**: Spring Boot `3.5.16` (with security-patched Tomcat `10.1.63`, Jackson `2.21.10`, and PostgreSQL JDBC `42.7.15`), Spring Web MVC, Spring Security 6, Spring JDBC (`JdbcClient` with explicit parameterized SQL), Bean Validation (`jakarta.validation`), Flyway (`flyway-core`, `flyway-database-postgresql`).
- **UI Strategy**: Server-rendered **Thymeleaf** templates + semantic modern HTML5 (`<dialog>`, `<progress>`, `<details>`) + custom responsive CSS (dark/light mode via CSS custom properties & `color-scheme`) + lightweight zero-dependency ES module (`app.js`) for keyboard shortcuts, theme persistence, and chart tooltips. Detailed justification recorded in `docs/DECISIONS.md`.
- **Database Strategy**:
  - **Production & CI Integration**: **PostgreSQL 16** (`postgres:16-alpine` in `docker-compose.yml` and Testcontainers PostgreSQL 16 in GitHub Actions CI).
  - **Fast Local Run & Unit/Slice Tests**: **H2** (`MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH`) when `DB_URL` is unset, because Docker and PostgreSQL are not installed on the authoring Windows host.
  - **SQL Rule**: Every Flyway migration (`src/main/resources/db/migration/V*.sql`) uses standard PostgreSQL-compatible ANSI/DDL SQL with zero H2-specific syntax.
- **Zero-Key Demo Mode vs Live Mode**:
  - When `.env` / `APP_PASSWORD_HASH` / `APP_ADMIN_PASSWORD` is absent, the app boots cleanly with zero errors in visibly badged **Demo Mode** (ephemeral BCrypt-hashed demo session credential + quick Demo sign-in button on `/login`, offline-safe GitHub stats fallback explicitly labeled `Demo Mode`).
  - **Live Mode** toggle switches runtime external integrations (live GitHub REST API public commit fetching for configured username) and reflects configured BCrypt auth / database status.

---

## 4. Feature Requirements

1. **Plan View (`/plan`)**: Phases, editable weeks, phase gates, linked resources, overall & per-phase progress bars, inline editing of phases and week targets/topics.
2. **Daily Log (`/logs`)**: Date, hours studied (`0.0–16.0`), what shipped, what blocked me, next step, phase/week linkage, edit/delete entries, consecutive daily streak & longest streak counter.
3. **Weekly Review (`/review`)**: Week selector, logged hours vs effective budget (term/summer/exam-adjusted), active phase gate completion %, slippage calculation in weeks (expected vs actual cumulative progress/gates, highlighting 3–4 week tolerance), deterministic `"ON_TRACK" / "BUFFER" / "EXAM_PREP" / "BEHIND"` verdict + concrete scope-cut guidance.
4. **Exam Mode (`/exams`)**: CRUD for DAW exam dates (subject, title, exam date, notes); automatic `[exam_date - 10d, exam_date]` -> `2.0h/wk` review-only budget override and `[exam_date + 1d, exam_date + 7d]` -> `BUFFER` week classification previewed across affected weeks.
5. **Gate Checklist (`/gates`)**: Per-phase gate checklist items, completion toggles, validated HTTP(S) evidence links (`repoUrl`, `liveUrl`, `writeupUrl`), phase gate sign-off progress.
6. **Resource Tracker (`/resources`)**: Filterable tracker across all 15 seeded + user-added resources; status (`TODO`, `DOING`, `DONE`), hours spent, markdown/plain notes, phase assignment, safe external URLs.
7. **Stats Page (`/stats`)**: Accessible server-rendered SVG hours-per-week vs budget bar chart, 28-week consistency heatmap, and commits-per-day visualization powered by GitHub REST API (public events/commits for `nadir-belarbi` or configured username, cached with graceful rate-limit/offline handling and Demo/Live mode toggle).
8. **Markdown Export (`/export` & CLI/CI generator)**: Deterministic Markdown weekly report generator (`study-log` ready: summary table, streak, verdict, shipped items, blockers, next steps, gate & resource deltas) with copy/download UI and a scheduled weekly GitHub Action updating `reports/WEEKLY_REPORT.md`.
9. **Security & Auth**:
   - Single-user session auth with `BCryptPasswordEncoder(12)`, zero secrets in git (`.env.example` provided, `.env` gitignored).
   - Per-client sliding-window login rate limiter (`5` failed attempts / `15` minutes -> HTTP `429`).
   - Synchronizer-token CSRF protection on all state-mutating requests (`POST`/`PUT`/`DELETE`).
   - Strict response headers: `Content-Security-Policy`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, `Permissions-Policy`.
   - Strict Bean Validation + `http/https` URL scheme allowlisting on all evidence/resource URLs (blocks `javascript:` / `data:` XSS vectors).
10. **UX Polish**: Dark/light mode toggle (`t`), keyboard shortcut help modal (`?`), fast navigation (`g p` Plan, `g l` Logs, `g r` Review, `g e` Exams, `g g` Gates, `g s` Stats, `g x` Export, `n` focus quick-add), mobile-responsive layout.

---

## 5. Quality, CI & Delivery Milestones

- **Verification Command**: `./mvnw verify` (runs Checkstyle lint, unit tests, MockMvc security/web integration tests, Testcontainers PostgreSQL 16 tests when Docker is available or `-DrequireDocker=true` in CI, and enforces **>= 80% JaCoCo line/instruction coverage** on backend logic).
- **CI Workflows**:
  - `.github/workflows/ci.yml`: Build, Checkstyle lint, unit + PostgreSQL 16 Testcontainers integration tests (`-DrequireDocker=true`), JaCoCo 80% gate, Docker image build + Trivy vulnerability scan.
  - `.github/workflows/weekly-report.yml`: Scheduled (`cron: '0 20 * * 0'` Sundays + `workflow_dispatch`) job generating/updating `reports/WEEKLY_REPORT.md`.
- **Milestone Sequence (Feature Branch -> PR -> Green CI -> Merge -> Release Tag)**:
  - **M1**: Repo setup, CI, Dockerfile + `docker-compose.yml`, Spring Boot skeleton, Flyway core schema, single-user auth + rate limiting + CSRF + security headers (`v0.1.0`).
  - **M2**: Flyway seed migration for 40-week DAW study plan + editable Plan view (`v0.2.0`).
  - **M3**: Daily log CRUD + consecutive/best streak engine (`v0.3.0`).
  - **M4**: DAW exam calendar CRUD + automatic 10-day `2h` override & post-exam buffer + Weekly Review verdict/slippage engine (`v0.4.0`).
  - **M5**: Phase gate checklist + evidence URLs + Resource tracker CRUD (`v0.5.0`).
  - **M6**: Stats page (SVG weekly hours chart, consistency heatmap, GitHub public commits API integration with caching & Demo/Live mode) (`v0.6.0`).
  - **M7**: Markdown weekly report exporter UI/endpoint + scheduled GitHub Action (`v0.7.0`).
  - **M8**: Ruthless security audit, Checkstyle/JaCoCo check, UI screenshots, `README.md`, `docs/DECISIONS.md`, `docs/ARCHITECTURE.md`, `docs/SECURITY.md`, `docs/DAILY_LOG.md`, release `v1.0.0`.
