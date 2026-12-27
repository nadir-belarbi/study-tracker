# DAW & Backend Engineering Study Tracker (`study-tracker`)

[![CI](https://github.com/nadir-belarbi/study-tracker/actions/workflows/ci.yml/badge.svg)](https://github.com/nadir-belarbi/study-tracker/actions/workflows/ci.yml)
[![Weekly Report](https://github.com/nadir-belarbi/study-tracker/actions/workflows/weekly-report.yml/badge.svg)](https://github.com/nadir-belarbi/study-tracker/actions/workflows/weekly-report.yml)

Production-grade learning-progress tracker tailored for a **1st-year DAW (*Desarrollo de Aplicaciones Web*) student in Madrid, Spain** (graduating June 2028) targeting a software engineering internship and junior backend/web role.

Built with **Java 21**, **Spring Boot 3.5.16**, **PostgreSQL 16 + Flyway**, **Spring `JdbcClient` (explicit parameterized SQL)**, **Spring Security 6 (BCrypt-12, sliding-window login rate limiting, CSRF, strict zero-`unsafe-inline` CSP)**, and an accessible **Thymeleaf + Modern HTML5/CSS (`light-dark()`, native `<dialog>`, server-rendered SVG charts)** UI.

---

## Screenshots

### 1. 40-Week Curriculum & Capacity Plan (Light Mode)
![40-Week DAW & Backend Engineering Plan](docs/screenshots/plan-light.png)

### 2. Weekly Review & Automatic DAW Exam Protocol (`2.00h` 10-Day Pre-Exam Cap)
![Weekly Review with DAW Exam Mode Active](docs/screenshots/weekly-review-exam-mode.png)

### 3. Analytics, 28-Week Consistency Heatmap & Live Public GitHub Commits (Dark Mode)
![Dark Mode Analytics, Consistency Heatmap, and Public GitHub Commits](docs/screenshots/stats-dark.png)

---

## Features

1. **Editable 40-Week Plan (`/plan`)**: Seeded via Flyway (`V2__seed_daw_study_plan.sql`) with 6 core phases (`Weeks 1–8` Foundations through `Weeks 37–40` Package & Apply), an optional Cloud/GitHub side track (excluded from slippage penalties), progress bars, and inline `<dialog>` editors for phases, weeks, and capacity budgets (`8h/wk` term, `13.5h/wk` summer).
2. **Daily Log & Streak Engine (`/logs`)**: Record daily hours, shipped deliverables, blockers, and exact next actions; automatic curriculum-week linking, same-day upsert, and consecutive active-day streak tracking (with yesterday grace window and `0h` blocker exclusion).
3. **Weekly Review & Slippage Verdict (`/review`)**: Compares logged hours against effective weekly budget, evaluates phase gate progress, computes cumulative schedule slippage in weeks against the `3–4` week tolerance band, and outputs DAW-first scope-cut guidance (*cut optional project features, never DAW exam or Spanish class hours*).
4. **DAW Exam Mode (`/exams`)**: Register DAW module exam dates; automatically caps weekly study budget at **`2.00h` (review only)** during `[exam_date - 10 days, exam_date]` and classifies `[exam_date + 1 day, exam_date + 7 days]` as a post-exam **`BUFFER`** week (`EXAM_PREP` takes strict precedence when exams cluster).
5. **Phase Gate Checklists & Evidence Sign-Off (`/gates`)**: Per-phase gate criteria toggles plus strictly validated `http/https` evidence links (`repoUrl`, `liveUrl`, `writeupUrl`) blocking `javascript:`/`data:` XSS schemes.
6. **Resource Tracker (`/resources`)**: Filterable tracker across all 17 seeded + custom resources (`mooc.fi`, `Exercism`, `CS50x`, `Pro Git`, `OverTheWire Bandit`, `pgexercises.com`, `Spring Boot Guides`, `NeetCode`, `PortSwigger`, `OWASP`, `Hugging Face`, `pgvector`, `LangGraph`, `MCP Spec`, `AWS`, `GitHub Foundations`) with `TODO`/`DOING`/`DONE` status, hours spent, and notes.
7. **Analytics & Live GitHub Integration (`/stats`)**: CSP-clean server-rendered SVG charts for W1–W40 Hours vs Effective Budget, 28-week (196-day) consistency heatmap, and 28-day public GitHub commit cadence (`GET /users/{u}/repos` + deduplicated `/commits`, 15-minute TTL cache, explicit **Demo Mode** vs **Live Mode** toggle).
8. **Markdown Weekly Report & Scheduled GitHub Action (`/export`)**: Generates `learning-log`-ready GitHub-Flavored Markdown with copy/download actions and a scheduled Sunday workflow (`.github/workflows/weekly-report.yml`) regenerating [`reports/WEEKLY_REPORT.md`](reports/WEEKLY_REPORT.md).
9. **Hardened Single-User Auth**: `BCryptPasswordEncoder(12)`, zero secrets in git, bounded per-IP sliding-window login rate limiter (`429 Too Many Requests` after 5 failures / 15m), synchronizer-token CSRF, session fixation migration, and Zero-Key Demo Mode when `.env` is absent.
10. **Dark Mode, Keyboard Shortcuts & Responsive Tables**: System-aware `color-scheme: light dark` with FOUC-free override (`t`), keyboard navigation (`?`, `g p`, `g l`, `g r`, `g e`, `g g`, `g u`, `g s`, `g x`, `n`), and `@container` stacked mobile tables.

---

## Architecture

```mermaid
flowchart LR
    Client["Browser\n(Semantic HTML5 + CSS light-dark + ES Module)"]
    Sec["Spring Security 6\n(BCrypt-12 · Rate Limiter · CSRF · Strict CSP)"]
    Web["MVC Controllers\n(Bean Validation + GlobalExceptionHandler)"]
    Svc["Domain Services\n(ExamProtocolEngine · StreakCalculator · WeeklyReviewService\nStatsService · GithubActivityClient · MarkdownReportService)"]
    Repo["JDBC Repositories\n(Parameterized Spring JdbcClient)"]
    Flyway["Flyway SQL Migrations\n(V1 Schema · V2 40-Week Seed)"]
    PG[("PostgreSQL 16 (Docker / CI)\nH2 MODE=PostgreSQL (Local)")]
    GH["GitHub REST API\n(Public Commits · 15m Cache)"]

    Client --> Sec --> Web --> Svc
    Svc --> Repo --> PG
    Flyway --> PG
    Svc --> GH
```

Detailed documentation:
- [`SPEC.md`](SPEC.md) — Product, curriculum, and domain rules single source of truth
- [`docs/DECISIONS.md`](docs/DECISIONS.md) — Architectural Decision Records (ADRs 001–006)
- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) — Layering, ER diagram, and core algorithms
- [`docs/SECURITY.md`](docs/SECURITY.md) — Threat controls, CSP, rate limiting, and Trivy/VEX posture
- [`docs/DAILY_LOG.md`](docs/DAILY_LOG.md) — Milestone build chronicle & Local-H2 vs CI-PostgreSQL verification matrix

---

## Quick Start

### Option A: One-Command Docker Compose (PostgreSQL 16 + App)

Requires Docker Desktop / Docker Engine with Compose v2:

```bash
cp .env.example .env
# Optional: set APP_INITIAL_PASSWORD or a BCrypt-12 APP_PASSWORD_HASH in .env
docker compose up --build
```

Open `http://localhost:8080`. Health endpoint: `http://localhost:8080/actuator/health`.

### Option B: Zero-Key Local Run (Maven Wrapper + Java 21, No Docker Required)

Requires JDK 21 (`JAVA_HOME` pointing to Temurin 21). Boots cleanly with no `.env` file in **Zero-Key Demo Mode** on local H2 (`MODE=PostgreSQL`):

```bash
# Linux / macOS
./mvnw spring-boot:run

# Windows PowerShell
.\mvnw.cmd spring-boot:run
```

Run the full verification gate (Checkstyle lint + unit/MockMvc tests + JaCoCo >= 80% coverage check):

```bash
./mvnw -B verify
```

In environments with a running Docker daemon (including GitHub Actions CI), enforce the real PostgreSQL 16 Testcontainers suite:

```bash
./mvnw -B verify -DrequireDocker=true
```

---

## Verification Transparency (Local H2 vs CI PostgreSQL 16)

| Check | Local Workstation (Windows, No Docker) | GitHub Actions CI (`ubuntu-latest`) |
| :--- | :--- | :--- |
| Checkstyle Lint + Java 21 Release Build | Verified (`0` violations) | Verified |
| Unit + MockMvc Security/Controller Suite (~95% line coverage) | Verified on H2 (`MODE=PostgreSQL`) | Verified |
| Live Browser UI Walkthrough + Live GitHub Public Commits API | Verified on packaged JAR (`0` console/CSP errors) | Covered via MockMvc + `HttpServer` tests |
| **PostgreSQL 16 (`postgres:16-alpine`) Flyway + Full CRUD IT** | Skipped locally with explicit diagnostic (no local Docker daemon) | **Verified via Testcontainers `1.21.4` (`-DrequireDocker=true`)** |
| **Docker Multi-Stage Build + Trivy `0.77.0` HIGH/CRITICAL Scan** | Not run locally (no local Docker daemon) | **Verified (`--exit-code 1`) on every PR** |

---

## Keyboard Shortcuts

| Shortcut | Action |
| :--- | :--- |
| `g` then `p` | Open 40-Week Study Plan (`/plan`) |
| `g` then `l` | Open Daily Study Log (`/logs`) |
| `g` then `r` | Open Weekly Review (`/review`) |
| `g` then `e` | Open DAW Exam Mode (`/exams`) |
| `g` then `g` | Open Phase Gate Checklists (`/gates`) |
| `g` then `u` | Open Resource Tracker (`/resources`) |
| `g` then `s` | Open Analytics & GitHub Heatmap (`/stats`) |
| `g` then `x` | Open Weekly Markdown Exporter (`/export`) |
| `n` | Focus primary quick-entry control on current screen |
| `t` | Toggle light / dark color scheme |
| `?` | Open or close keyboard shortcuts modal |

---

## What I Would Improve Next (Top 10 Highest-Leverage Improvements)

1. **Optional `GITHUB_TOKEN` Support for Higher Rate Limits**: Allow an optional fine-grained read-only token header in `GithubActivityClient` to raise GitHub's unauthenticated `60 req/hr` ceiling to `5,000 req/hr` while keeping public-only repo filtering.
2. **Persistent PostgreSQL Backing for Scheduled `weekly-report.yml`**: Wire `secrets.DB_URL` in GitHub Actions to a managed free-tier PostgreSQL instance (e.g., Neon/Supabase) so Sunday cron runs reflect live production logs automatically.
3. **iCalendar (`.ics`) Import & Export for DAW Exam Dates**: Import official Madrid DAW school exam calendars directly into `/exams` and export `2h` pre-exam study blocks back to Google/Apple Calendar.
4. **Full JSON / SQL Snapshot Backup & Restore**: Add an authenticated `/export/backup.json` download and validated import endpoint so local H2 data can migrate into Docker PostgreSQL in one click.
5. **PortSwigger Lab Progress Sub-Tracker**: Dedicated Phase 3 table tracking individual PortSwigger lab names, vulnerability categories (SQLi, XSS, CSRF, SSRF, IDOR), completion dates, and remediation links.
6. **Spring Boot 4.x / Spring Framework 7 Migration**: Upgrade once ecosystem starters settle so the 5 VEX-documented Spring Framework `6.2.19` non-applicable/mitigated advisories in `.trivyignore` are eliminated upstream without overrides.
7. **Distributed Rate Limiting & Persistent Sessions**: Back `LoginRateLimiter` and HTTP sessions with PostgreSQL (`spring-session-jdbc`) so lockout counters and sessions survive container restarts.
8. **Playwright E2E Regression Suite in CI**: Run headless Playwright tests against the `docker-compose.yml` stack (`app` + `postgres:16-alpine`) in GitHub Actions to regression-test keyboard shortcuts and `<dialog>` interactions on every PR.
9. **Spanish Class & Summer Hackathon Capacity Overlay**: Model recurring weekly Spanish class hours and summer-only hackathon sprints directly in `ExamProtocolEngine` alongside DAW exam overrides.
10. **WebAuthn / Passkey Second Factor**: Add optional passkey login alongside BCrypt-12 password authentication for public cloud deployments.
