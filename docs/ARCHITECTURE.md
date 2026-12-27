# System Architecture (`ARCHITECTURE.md`)

`study-tracker` is a clean, modular, single-deployable Spring Boot 3.5 web application backed by PostgreSQL 16 (and H2 in PostgreSQL compatibility mode for zero-dependency local runs).

---

## 1. High-Level Component Architecture

```mermaid
flowchart TD
    Browser["Browser (HTML5 + CSS light-dark + ES Module app.js)"]
    FilterChain["Spring Security 6 Filter Chain\n(RateLimitingLoginFilter + CSRF + Strict CSP Headers)"]
    Controllers["Web MVC Controllers\n(Auth, Plan, DailyLog, Exam, WeeklyReview, Gate, Resource, Stats, Export)"]
    Services["Application & Domain Services\n(PlanService, DailyLogService, StreakCalculator, ExamProtocolEngine,\nWeeklyReviewService, GateService, ResourceService, UrlPolicyValidator,\nStatsService, GithubActivityClient, MarkdownReportService)"]
    Repos["JDBC Repositories (Parameterized JdbcClient)\n(PlanRepository, DailyLogRepository, ExamRepository,\nGateRepository, ResourceRepository)"]
    Flyway["Flyway Migrations\n(V1__core_schema.sql, V2__seed_daw_study_plan.sql)"]
    DB[("PostgreSQL 16 (Prod / Docker / CI)\nor H2 MODE=PostgreSQL (Local)")]
    GH["GitHub Public REST API\n(api.github.com — Live Mode only, 15m cache)"]
    CLI["Headless CLI Runner (ReportExportRunner)\nScheduled GitHub Action -> reports/WEEKLY_REPORT.md"]

    Browser -->|"HTTPS / HTTP + Synchronizer CSRF"| FilterChain
    FilterChain --> Controllers
    Controllers --> Services
    CLI --> Services
    Services --> Repos
    Services -->|"GET /users/{u}/repos & /commits"| GH
    Repos --> DB
    Flyway --> DB
```

---

## 2. Package & Layer Responsibilities

| Package | Responsibility | Key Classes |
| :--- | :--- | :--- |
| `dev.nadir.studytracker.domain` | Immutable Java `record` domain entities, value objects, and enums; zero framework annotations. | `StudentSettings`, `Phase`, `StudyWeek`, `DailyLog`, `StreakSummary`, `DawExam`, `WeekMode`, `WeekBudgetResolution`, `WeeklyReviewReport`, `GateItem`, `ResourceItem`, `ResourceStatus` |
| `dev.nadir.studytracker.service` | Deterministic business rules, exam protocol resolution, streak & slippage math, URL security policy, GitHub commit aggregation, Markdown generation. | `PlanService`, `DailyLogService`, `StreakCalculator`, `ExamProtocolEngine`, `WeeklyReviewService`, `GateService`, `ResourceService`, `UrlPolicyValidator`, `StatsService`, `GithubActivityClient`, `MarkdownReportService`, `ReportExportRunner` |
| `dev.nadir.studytracker.repository` | Explicit parameterized SQL data access via Spring `JdbcClient`; zero ORM magic. | `PlanRepository`, `DailyLogRepository`, `ExamRepository`, `GateRepository`, `ResourceRepository` |
| `dev.nadir.studytracker.security` | Single-user BCrypt-12 credentials, Zero-Key Demo isolation, sliding-window IP rate limiter, HTTP security headers & CSRF filter chain. | `SecurityConfig`, `SingleUserCredentialsProvider`, `LoginRateLimiter`, `RateLimitingLoginFilter` |
| `dev.nadir.studytracker.web` | Thin `@Controller` endpoints with Jakarta Bean Validation DTOs, centralized error handling, and global view attributes. | `AuthController`, `PlanController`, `DailyLogController`, `ExamController`, `WeeklyReviewController`, `GateController`, `ResourceController`, `StatsController`, `ExportController`, `GlobalModelAdvice`, `GlobalExceptionHandler` |
| `dev.nadir.studytracker.config` | Strongly-typed `@ConfigurationProperties`, injectable `Clock`, and runtime Demo/Live mode toggle state. | `AppProperties`, `ClockConfig`, `RuntimeModeService` |

---

## 3. Relational Schema (`V1__core_schema.sql`)

```mermaid
erDiagram
    STUDENT_SETTINGS {
        bigint id PK
        varchar student_name
        numeric term_weekly_hours
        numeric summer_weekly_hours
        numeric exam_prep_weekly_hours
        date summer_start_date
        date summer_end_date
        int expected_slippage_weeks
        varchar github_username
    }
    PHASES {
        bigint id PK
        int phase_number UK
        varchar title
        varchar date_range_label
        varchar gate_description
        boolean is_side_track
        varchar repo_url
        varchar live_url
        varchar writeup_url
        boolean gate_completed
    }
    STUDY_WEEKS {
        bigint id PK
        bigint phase_id FK
        int week_number UK
        date start_date
        date end_date
        varchar focus_topics
        varchar deliverable_target
        boolean completed
    }
    GATE_ITEMS {
        bigint id PK
        bigint phase_id FK
        int sort_order
        varchar label
        boolean completed
    }
    RESOURCES {
        bigint id PK
        bigint phase_id FK
        varchar title
        varchar url
        varchar category
        varchar status
        numeric hours_spent
        text notes
        boolean optional_resource
    }
    DAILY_LOGS {
        bigint id PK
        date log_date UK
        bigint week_id FK
        numeric hours_studied
        varchar shipped
        varchar blockers
        varchar next_step
    }
    DAW_EXAMS {
        bigint id PK
        varchar subject
        varchar title
        date exam_date
        varchar notes
    }

    PHASES ||--o{ STUDY_WEEKS : "contains"
    PHASES ||--o{ GATE_ITEMS : "gated_by"
    PHASES ||--o{ RESOURCES : "links"
    STUDY_WEEKS ||--o{ DAILY_LOGS : "tracks"
```

---

## 4. Core Domain Algorithms

1. **DAW Exam Protocol Precedence (`ExamProtocolEngine`)**:
   - Each `DawExam(examDate)` defines two inclusive intervals:
     - **Prep Window**: `[examDate - 10 days, examDate]` -> forces weekly target to `examPrepWeeklyHours` (`2.00h` review-only).
     - **Buffer Window**: `[examDate + 1 day, examDate + 7 days]` -> marks overlapping study week as `BUFFER` (catch-up/decompression without "behind" penalty).
   - When multiple DAW exams cluster, `EXAM_PREP` strictly overrides `BUFFER` so pre-exam protection is never lost.
2. **Consecutive Study Streak (`StreakCalculator`)**:
   - Only logs with `hoursStudied > 0` qualify as active streak days (allowing honest `0.0h` blocker entries).
   - Current streak counts backward from `today` if logged today, or from `today - 1 day` if yesterday was active (grace window while today is still underway); otherwise resets to `0`.
3. **Slippage & Verdict (`WeeklyReviewService`)**:
   - `slippageWeeks = max(0, elapsedScheduledCoreWeeks - completedCoreWeeks)` (side-track Phase 7 is excluded from slippage penalties).
   - Compares `slippageWeeks` against `expectedSlippageWeeks` (`4 weeks` default) and issues actionable guidance: **cut optional project feature scope, pause side-track badges, never cut DAW exam or Spanish class hours**.
