# Security Posture & Controls (`SECURITY.md`)

`study-tracker` applies defense-in-depth across authentication, rate limiting, session handling, input/URL validation, SQL execution, HTTP response headers, and container/dependency scanning.

---

## 1. Authentication & Secret Hygiene

- **Password Hashing**: `BCryptPasswordEncoder` with work factor **12** (`SecurityConfig#passwordEncoder`).
- **Zero Secrets in Git**:
  - `.gitignore` excludes `.env` and `.env.*` (retaining only `.env.example`).
  - Configured credentials come strictly from environment variables (`APP_USERNAME`, `APP_PASSWORD_HASH`, or local bootstrap `APP_INITIAL_PASSWORD`).
  - `SingleUserCredentialsProvider` validates that `APP_PASSWORD_HASH` begins with a real BCrypt prefix (`$2a$`, `$2b$`, or `$2y$`) and fails fast on startup if a plaintext string is mistakenly supplied.
- **Zero-Key Demo Mode Isolation**:
  - When neither `APP_PASSWORD_HASH` nor `APP_INITIAL_PASSWORD` is set, the application generates a 96-bit `SecureRandom` ephemeral secret per boot (hashed with BCrypt) and enables `POST /auth/demo-login` for local evaluation.
  - As soon as `APP_PASSWORD_HASH` or `APP_INITIAL_PASSWORD` is configured, `POST /auth/demo-login` is hard-disabled with **HTTP `403 Forbidden`** (verified in `SecurityIntegrationTest#forbidsDemoLoginEndpointWhenExplicitCredentialsAreConfigured`).

---

## 2. Login Brute-Force Rate Limiting

- **Control**: `RateLimitingLoginFilter` + `LoginRateLimiter` registered before `UsernamePasswordAuthenticationFilter`.
- **Policy**: Per-client sliding window allowing at most **5 failed attempts within 15 minutes (`900s`)** (configurable via `app.auth.*`). Exceeding the threshold short-circuits authentication with **HTTP `429 Too Many Requests`** and `Retry-After: 900`.
- **Anti-Spoofing & Memory Safety**:
  - Keys off `HttpServletRequest#getRemoteAddr()` rather than untrusted client-supplied `X-Forwarded-For` headers.
  - Bounds the in-memory tracking map to `4,096` distinct keys with expired-bucket eviction so an IP-flood attack cannot cause `OutOfMemoryError`.

---

## 3. Session, CSRF & Open-Redirect Protections

- **CSRF**: Spring Security synchronizer-token CSRF protection is active on every state-changing endpoint (`POST /login`, `POST /logout`, `POST /auth/demo-login`, `POST /mode/toggle`, and all domain mutations). Unauthenticated/tokenless `POST` requests are rejected with `403 Forbidden`.
- **Session Fixation & Cookie Flags**: `sessionFixation().migrateSession()` (plus explicit session rotation on `/auth/demo-login`), `HttpOnly: true`, `SameSite: Lax`, and full session invalidation + `JSESSIONID` deletion on `POST /logout`.
- **Open Redirect Prevention**: `AuthController#sanitizeLocalPath` rejects protocol-relative (`//evil.com`), external, or backslash-escaped `returnTo` parameters, falling back safely to `/plan`.

---

## 4. XSS, Content-Security-Policy & Stored URL Validation

- **Strict CSP (Zero `'unsafe-inline'`)**:
  ```http
  Content-Security-Policy: default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:; font-src 'self'; connect-src 'self'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'
  ```
- **Additional Hardened Headers**:
  - `X-Frame-Options: DENY`
  - `X-Content-Type-Options: nosniff`
  - `Referrer-Policy: strict-origin-when-cross-origin`
  - `Permissions-Policy: camera=(), microphone=(), geolocation=(), payment=()`
- **HTML Auto-Escaping**: All user fields render via Thymeleaf `th:text` / `th:value` (never `th:utext`).
- **Stored URL Scheme Allowlisting (`UrlPolicyValidator`)**: Every evidence link (`repoUrl`, `liveUrl`, `writeupUrl`) and resource link (`url`) is parsed via `java.net.URI` and restricted strictly to `http` or `https` with a non-blank host—blocking `javascript:`, `data:`, and `file:` XSS payloads with HTTP `400 Bad Request`.

---

## 5. SQL Injection & Data Binding Hardening

- **Parameterized Queries Only**: 100% of database statements use `JdbcClient` named bind parameters (`:param`); zero user input is ever concatenated into SQL strings.
- **Database Constraints**: PostgreSQL `CHECK` constraints enforce domain bounds (`hours_studied` `0..24`, `status IN ('TODO','DOING','DONE')`, `end_date >= start_date`) as a second line of defense behind Jakarta Bean Validation (`@Valid`).
- **DataBinder Collection Cap**: `GlobalModelAdvice#configureDataBinder` restricts `WebDataBinder#setAutoGrowCollectionLimit(32)`.

---

## 6. Container Hardening & Trivy Vulnerability Scanning

- **Non-Root Runtime Image**: `Dockerfile` runs `apk --no-cache upgrade` on `eclipse-temurin:21-jre-alpine` and executes the JVM as unprivileged `appuser:appgroup`.
- **Automated CI Vulnerability Gate**: `.github/workflows/ci.yml` scans the built Docker image with `ghcr.io/aquasecurity/trivy:0.77.0` (`--severity CRITICAL,HIGH --exit-code 1`).
- **Supply-Chain & VEX Transparency**:
  - Trivy runs inside an isolated container rather than an unpinned third-party composite action.
  - Upgrading to Spring Boot `3.5.16` + Tomcat `10.1.63` + Jackson `2.21.10` + pgjdbc `42.7.15` resolved all 47 fixable library CVEs and all Alpine OS CVEs (`0` OS vulnerabilities).
  - The 5 advisories listed in `.trivyignore` (`CVE-2026-59282`, `CVE-2026-47889`, `CVE-2026-47884`, `CVE-2026-47890`, `CVE-2026-59313`) apply to Spring Framework `6.2.19` where upstream OSS fixes exist only in Spring Framework `7.0.9+` (Spring Boot 4.x); each is either non-applicable (WebFlux/Jetty, `XsltView`, `SseEmitter`) or mitigated in code (`autoGrowCollectionLimit=32`).
