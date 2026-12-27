INSERT INTO student_settings (
    id,
    student_name,
    program_label,
    graduation_label,
    career_goal,
    term_weekly_hours,
    summer_weekly_hours,
    exam_prep_weekly_hours,
    summer_start_date,
    summer_end_date,
    plan_start_date,
    expected_slippage_weeks,
    priority_order,
    github_username
) VALUES (
    1,
    'Nadir',
    '1st-Year DAW (Desarrollo de Aplicaciones Web) · Madrid, Spain',
    'June 2028',
    'Strong software engineering internship, then junior backend/web job',
    8.00,
    13.50,
    2.00,
    DATE '2026-06-07',
    DATE '2026-09-12',
    DATE '2026-01-04',
    4,
    '1. DAW exams > 2. Spanish classes > 3. Study plan > 4. Hackathons (summer only)',
    'nadir-belarbi'
);

INSERT INTO phases (phase_number, title, date_range_label, focus_summary, gate_description, is_side_track) VALUES
(1, 'Weeks 1–8 · Foundations', 'Jan 4 – Feb 28', 'Java, Git, Linux CLI, SQL', 'Small web app with database, tests, CI green, live URL', FALSE),
(2, 'Weeks 9–16 · Spring Boot API & Docker', 'Mar 1 – Apr 25', 'Spring Boot API, auth, Docker, CI', 'API with login, tenant isolation, Docker', FALSE),
(3, 'Weeks 17–22 · Web Security', 'Apr 26 – Jun 6', 'Web security & vulnerability remediation', 'About 20 PortSwigger labs, write-up #1, fixes added to the API', FALSE),
(4, 'Weeks 23–29 · LLM APIs, RAG & Evals', 'Jun 7 – Jul 25', 'LLM APIs, RAG pipelines, evaluation harnesses', 'RAG project with a 50-query eval set and a leak test, write-up #2', FALSE),
(5, 'Weeks 30–36 · Agents, Policy Gate & MCP Auth', 'Jul 26 – Sep 12', 'Agents, deterministic policy gate, MCP auth', 'Agent that blocks out-of-policy calls, with tests', FALSE),
(6, 'Weeks 37–40 · Package & Apply', 'Sep 13 – Oct 10', 'Portfolio packaging, technical write-ups, targeted outreach', '3 pinned repos, 3 write-ups, 10–15 targeted messages', FALSE),
(7, 'Side Track · Cloud & GitHub (Optional)', 'Flexible · Never above DAW', 'AWS Cloud Practitioner & GitHub Foundations (optional)', 'AWS Cloud Practitioner via AWS Student Rewards badges; GitHub Foundations only if voucher is free', TRUE);

-- Phase 1: Weeks 1-8 (Jan 4 - Feb 28)
INSERT INTO study_weeks (phase_id, week_number, start_date, end_date, focus_topics, deliverable_target) VALUES
((SELECT id FROM phases WHERE phase_number = 1), 1, DATE '2026-01-04', DATE '2026-01-10', 'Java types, control flow, OOP basics & Linux CLI navigation', 'Complete mooc.fi Java Part 1–2 and Bandit levels 0–10'),
((SELECT id FROM phases WHERE phase_number = 1), 2, DATE '2026-01-11', DATE '2026-01-17', 'Java collections, streams, exceptions & Git branching workflow', 'Complete mooc.fi Part 3–4 and Pro Git chapters 1–3'),
((SELECT id FROM phases WHERE phase_number = 1), 3, DATE '2026-01-18', DATE '2026-01-24', 'Java interfaces, generics, JUnit 5 testing & Exercism drills', 'Solve 12 Exercism Java exercises with clean unit tests'),
((SELECT id FROM phases WHERE phase_number = 1), 4, DATE '2026-01-25', DATE '2026-01-31', 'Linux permissions, processes, shell pipelines & CS50x memory/HTTP concepts', 'Finish Bandit levels 11–20 and CS50x Web/SQL lectures'),
((SELECT id FROM phases WHERE phase_number = 1), 5, DATE '2026-02-01', DATE '2026-02-07', 'Relational modeling, SQL joins, aggregations & indexes', 'Complete pgexercises.com Basic, Joins, and Aggregation categories'),
((SELECT id FROM phases WHERE phase_number = 1), 6, DATE '2026-02-08', DATE '2026-02-14', 'JDBC parameterized queries, Flyway migrations & schema constraints', 'Scaffold Phase 1 web app with PostgreSQL schema and seed script'),
((SELECT id FROM phases WHERE phase_number = 1), 7, DATE '2026-02-15', DATE '2026-02-21', 'Automated unit/integration tests & GitHub Actions CI pipeline', 'Reach green CI build + test workflow on Phase 1 repository'),
((SELECT id FROM phases WHERE phase_number = 1), 8, DATE '2026-02-22', DATE '2026-02-28', 'Deployment, health checks, README polish & Phase 1 gate verification', 'Ship Phase 1 web app to live public URL with green CI');

-- Phase 2: Weeks 9-16 (Mar 1 - Apr 25)
INSERT INTO study_weeks (phase_id, week_number, start_date, end_date, focus_topics, deliverable_target) VALUES
((SELECT id FROM phases WHERE phase_number = 2), 9, DATE '2026-03-01', DATE '2026-03-07', 'Spring Boot 3 architecture, DI, configuration & REST controllers', 'Build core CRUD endpoints following Spring Boot guides'),
((SELECT id FROM phases WHERE phase_number = 2), 10, DATE '2026-03-08', DATE '2026-03-14', 'Bean Validation, RFC 7807 ProblemDetails error handling & NeetCode arrays/hashing', 'Add strict request validation + solve 6 NeetCode Easy problems'),
((SELECT id FROM phases WHERE phase_number = 2), 11, DATE '2026-03-15', DATE '2026-03-21', 'Spring Security authentication, BCrypt password hashing & sessions/tokens', 'Implement secure login and logout flows with integration tests'),
((SELECT id FROM phases WHERE phase_number = 2), 12, DATE '2026-03-22', DATE '2026-03-28', 'Multi-tenant data isolation & row-level ownership checks', 'Enforce tenant_id scoping across every repository query + negative tests'),
((SELECT id FROM phases WHERE phase_number = 2), 13, DATE '2026-03-29', DATE '2026-04-04', 'Multi-stage Dockerfiles, non-root containers & docker-compose Postgres', 'Run full API + PostgreSQL stack via single docker compose up command'),
((SELECT id FROM phases WHERE phase_number = 2), 14, DATE '2026-04-05', DATE '2026-04-11', 'Testcontainers PostgreSQL integration tests & NeetCode two-pointers/stack', 'Run Testcontainers DB suite in GitHub Actions + 6 NeetCode Easy problems'),
((SELECT id FROM phases WHERE phase_number = 2), 15, DATE '2026-04-12', DATE '2026-04-18', 'Structured logging, actuator health probes & rate limiting', 'Add login rate limiting and container healthchecks'),
((SELECT id FROM phases WHERE phase_number = 2), 16, DATE '2026-04-19', DATE '2026-04-25', 'API documentation, clean architecture review & Phase 2 gate sign-off', 'Verify Phase 2 gate: authenticated multi-tenant API running in Docker');

-- Phase 3: Weeks 17-22 (Apr 26 - Jun 6)
INSERT INTO study_weeks (phase_id, week_number, start_date, end_date, focus_topics, deliverable_target) VALUES
((SELECT id FROM phases WHERE phase_number = 3), 17, DATE '2026-04-26', DATE '2026-05-02', 'SQL injection, parameterized queries & PortSwigger SQLi labs', 'Complete 5 PortSwigger SQLi labs + review OWASP SQLi Cheat Sheet'),
((SELECT id FROM phases WHERE phase_number = 3), 18, DATE '2026-05-03', DATE '2026-05-09', 'Authentication flaws, broken access control (IDOR) & CSRF', 'Complete 5 PortSwigger Auth/Access-Control/CSRF labs'),
((SELECT id FROM phases WHERE phase_number = 3), 19, DATE '2026-05-10', DATE '2026-05-16', 'XSS, Content-Security-Policy, SSRF & HTTP security headers', 'Complete 5 PortSwigger XSS/SSRF labs + OWASP CSP Cheat Sheet'),
((SELECT id FROM phases WHERE phase_number = 3), 20, DATE '2026-05-17', DATE '2026-05-23', 'Path traversal, command injection, JWT/session attacks', 'Reach 20 total completed PortSwigger Web Security Academy labs'),
((SELECT id FROM phases WHERE phase_number = 3), 21, DATE '2026-05-24', DATE '2026-05-30', 'Adversarial security audit of Phase 2 Spring Boot API', 'Patch headers, auth, rate limits, and tenant checks in Phase 2 API with regression tests'),
((SELECT id FROM phases WHERE phase_number = 3), 22, DATE '2026-05-31', DATE '2026-06-06', 'Security engineering write-up #1 authoring & threat model review', 'Publish write-up #1 documenting findings and fixes applied to the API');

-- Phase 4: Weeks 23-29 (Jun 7 - Jul 25, Summer capacity)
INSERT INTO study_weeks (phase_id, week_number, start_date, end_date, focus_topics, deliverable_target) VALUES
((SELECT id FROM phases WHERE phase_number = 4), 23, DATE '2026-06-07', DATE '2026-06-13', 'LLM HTTP APIs, structured outputs, token budgets & retries', 'Complete Hugging Face LLM Course introductory modules + Java/Python client'),
((SELECT id FROM phases WHERE phase_number = 4), 24, DATE '2026-06-14', DATE '2026-06-20', 'Embeddings, chunking strategies & PostgreSQL pgvector indexing', 'Set up pgvector schema with HNSW/IVFFlat index and ingestion pipeline'),
((SELECT id FROM phases WHERE phase_number = 4), 25, DATE '2026-06-21', DATE '2026-06-27', 'Hybrid retrieval, citation grounding & context window assembly', 'Build end-to-end RAG query endpoint with source attribution'),
((SELECT id FROM phases WHERE phase_number = 4), 26, DATE '2026-06-28', DATE '2026-07-04', 'Evaluation dataset curation (50 queries) & retrieval recall/faithfulness metrics', 'Author deterministic 50-query RAG evaluation benchmark'),
((SELECT id FROM phases WHERE phase_number = 4), 27, DATE '2026-07-05', DATE '2026-07-11', 'Prompt injection, cross-tenant retrieval isolation & data leak testing', 'Implement automated tenant/secret leak test suite against RAG pipeline'),
((SELECT id FROM phases WHERE phase_number = 4), 28, DATE '2026-07-12', DATE '2026-07-18', 'Latency/cost tuning, CI eval regression gate & failure analysis', 'Wire 50-query eval + leak test checks into project automation'),
((SELECT id FROM phases WHERE phase_number = 4), 29, DATE '2026-07-19', DATE '2026-07-25', 'Engineering write-up #2 on RAG evaluation and leak prevention', 'Publish write-up #2 with quantitative eval metrics and Phase 4 gate sign-off');

-- Phase 5: Weeks 30-36 (Jul 26 - Sep 12, Summer capacity)
INSERT INTO study_weeks (phase_id, week_number, start_date, end_date, focus_topics, deliverable_target) VALUES
((SELECT id FROM phases WHERE phase_number = 5), 30, DATE '2026-07-26', DATE '2026-08-01', 'Stateful agent graphs, tool schemas & LangGraph execution model', 'Build minimal deterministic tool-calling workflow using LangGraph docs'),
((SELECT id FROM phases WHERE phase_number = 5), 31, DATE '2026-08-02', DATE '2026-08-08', 'Deterministic policy gates: allowlists, argument bounds & human-in-the-loop', 'Implement pre-execution policy interceptor blocking unauthorized tool calls'),
((SELECT id FROM phases WHERE phase_number = 5), 32, DATE '2026-08-09', DATE '2026-08-15', 'Model Context Protocol (MCP) architecture, transports & tool capabilities', 'Build MCP server exposing typed tools aligned with MCP specification'),
((SELECT id FROM phases WHERE phase_number = 5), 33, DATE '2026-08-16', DATE '2026-08-22', 'MCP authentication, scoped permissions & audit trail logging', 'Enforce authenticated principal & scope checks on every MCP tool call'),
((SELECT id FROM phases WHERE phase_number = 5), 34, DATE '2026-08-23', DATE '2026-08-29', 'Adversarial red-teaming: indirect prompt injection against policy gate', 'Write automated tests proving out-of-policy calls are deterministically blocked'),
((SELECT id FROM phases WHERE phase_number = 5), 35, DATE '2026-08-30', DATE '2026-09-05', 'End-to-end integration tests, observability & failure recovery', 'Verify >= 80% coverage on policy gate and MCP auth enforcement'),
((SELECT id FROM phases WHERE phase_number = 5), 36, DATE '2026-09-06', DATE '2026-09-12', 'Write-up #3 draft & Phase 5 gate sign-off before autumn DAW term', 'Complete Phase 5 gate: policy-gated MCP agent with passing security tests');

-- Phase 6: Weeks 37-40 (Sep 13 - Oct 10)
INSERT INTO study_weeks (phase_id, week_number, start_date, end_date, focus_topics, deliverable_target) VALUES
((SELECT id FROM phases WHERE phase_number = 6), 37, DATE '2026-09-13', DATE '2026-09-19', 'Polish & pin top 3 repositories (architecture diagrams, setup, zero dead code)', 'Pin 3 production-quality repos on GitHub with live demos/reproducible Docker runs'),
((SELECT id FROM phases WHERE phase_number = 6), 38, DATE '2026-09-20', DATE '2026-09-26', 'Finalize and proofread all 3 engineering write-ups + bilingual CV (ES/EN)', 'Publish 3 concise technical write-ups and tailored backend/web CV'),
((SELECT id FROM phases WHERE phase_number = 6), 39, DATE '2026-09-27', DATE '2026-10-03', 'Target company research (Madrid & remote EU) + personalized outreach Batch 1', 'Send 6–8 targeted engineering outreach messages referencing shipped work'),
((SELECT id FROM phases WHERE phase_number = 6), 40, DATE '2026-10-04', DATE '2026-10-10', 'Outreach Batch 2, interview drill loop & Phase 6 gate completion', 'Reach 10–15 targeted messages sent and complete interview prep checklist');

-- Phase Gate Checklist Items
INSERT INTO gate_items (phase_id, sort_order, label, completed) VALUES
((SELECT id FROM phases WHERE phase_number = 1), 1, 'Database-backed web application implemented with parameterized SQL', FALSE),
((SELECT id FROM phases WHERE phase_number = 1), 2, 'Automated unit and integration tests passing', FALSE),
((SELECT id FROM phases WHERE phase_number = 1), 3, 'GitHub Actions CI workflow green on main', FALSE),
((SELECT id FROM phases WHERE phase_number = 1), 4, 'Deployed and reachable at a live public URL', FALSE),

((SELECT id FROM phases WHERE phase_number = 2), 1, 'Spring Boot 3 API with secure BCrypt login and validation', FALSE),
((SELECT id FROM phases WHERE phase_number = 2), 2, 'Strict tenant isolation verified by negative integration tests', FALSE),
((SELECT id FROM phases WHERE phase_number = 2), 3, 'Dockerfile and docker-compose start API + PostgreSQL cleanly', FALSE),
((SELECT id FROM phases WHERE phase_number = 2), 4, 'CI pipeline builds, lints, and runs PostgreSQL integration tests', FALSE),

((SELECT id FROM phases WHERE phase_number = 3), 1, 'Completed ~20 PortSwigger Web Security Academy labs', FALSE),
((SELECT id FROM phases WHERE phase_number = 3), 2, 'Published technical security write-up #1', FALSE),
((SELECT id FROM phases WHERE phase_number = 3), 3, 'Hardening fixes and regression tests merged into Phase 2 API', FALSE),

((SELECT id FROM phases WHERE phase_number = 4), 1, 'RAG project backed by pgvector with grounded citations', FALSE),
((SELECT id FROM phases WHERE phase_number = 4), 2, '50-query evaluation harness measuring retrieval & answer quality', FALSE),
((SELECT id FROM phases WHERE phase_number = 4), 3, 'Automated prompt-injection / cross-tenant leak test passing', FALSE),
((SELECT id FROM phases WHERE phase_number = 4), 4, 'Published technical engineering write-up #2', FALSE),

((SELECT id FROM phases WHERE phase_number = 5), 1, 'Agent workflow with deterministic pre-execution policy gate', FALSE),
((SELECT id FROM phases WHERE phase_number = 5), 2, 'MCP authentication and scope checks enforced on tool calls', FALSE),
((SELECT id FROM phases WHERE phase_number = 5), 3, 'Automated tests proving out-of-policy calls are blocked', FALSE),

((SELECT id FROM phases WHERE phase_number = 6), 1, '3 polished, reproducible pinned repositories on GitHub', FALSE),
((SELECT id FROM phases WHERE phase_number = 6), 2, '3 published engineering write-ups linked from portfolio', FALSE),
((SELECT id FROM phases WHERE phase_number = 6), 3, '10–15 targeted internship/junior outreach messages sent', FALSE),

((SELECT id FROM phases WHERE phase_number = 7), 1, 'AWS Cloud Practitioner prep via AWS Student Rewards badges (only when DAW load permits)', FALSE),
((SELECT id FROM phases WHERE phase_number = 7), 2, 'GitHub Foundations exam (take only if voucher is 100% free)', FALSE);

-- Seeded Canonical Resources
INSERT INTO resources (phase_id, title, url, category, status, hours_spent, notes, optional_resource) VALUES
((SELECT id FROM phases WHERE phase_number = 1), 'mooc.fi Java Programming', 'https://java-programming.mooc.fi/', 'Java', 'TODO', 0.00, 'University of Helsinki Java Programming I & II exercises.', FALSE),
((SELECT id FROM phases WHERE phase_number = 1), 'Exercism Java', 'https://exercism.org/tracks/java', 'Java', 'TODO', 0.00, 'Idiomatic Java drills and test-driven exercises.', FALSE),
((SELECT id FROM phases WHERE phase_number = 1), 'CS50x', 'https://cs50.harvard.edu/x/', 'CS Fundamentals', 'TODO', 0.00, 'Core systems, memory, data structures, SQL, and HTTP foundations.', FALSE),
((SELECT id FROM phases WHERE phase_number = 1), 'Pro Git', 'https://git-scm.com/book/en/v2', 'Git', 'TODO', 0.00, 'Branching internals, rebasing, PR hygiene, and release tags.', FALSE),
((SELECT id FROM phases WHERE phase_number = 1), 'OverTheWire Bandit', 'https://overthewire.org/wargames/bandit/', 'Linux CLI', 'TODO', 0.00, 'Hands-on SSH, file permissions, pipes, and shell fluency.', FALSE),
((SELECT id FROM phases WHERE phase_number = 1), 'pgexercises.com', 'https://pgexercises.com/', 'SQL', 'TODO', 0.00, 'Interactive PostgreSQL queries: joins, aggregates, window functions.', FALSE),

((SELECT id FROM phases WHERE phase_number = 2), 'Spring Boot Guides', 'https://spring.io/guides', 'Backend', 'TODO', 0.00, 'Official task-focused guides on Spring MVC, Security, JDBC, and testing.', FALSE),
((SELECT id FROM phases WHERE phase_number = 2), 'NeetCode Easy List', 'https://neetcode.io/practice', 'Algorithms', 'TODO', 0.00, 'Steady interview problem solving (arrays, maps, two-pointers, trees).', FALSE),

((SELECT id FROM phases WHERE phase_number = 3), 'PortSwigger Web Security Academy', 'https://portswigger.net/web-security', 'Security', 'TODO', 0.00, 'Target: ~20 hands-on labs covering SQLi, XSS, CSRF, SSRF, IDOR, auth.', FALSE),
((SELECT id FROM phases WHERE phase_number = 3), 'OWASP Cheat Sheets', 'https://cheatsheetseries.owasp.org/', 'Security', 'TODO', 0.00, 'Defensive engineering checklists applied directly to Phase 2 API.', FALSE),

((SELECT id FROM phases WHERE phase_number = 4), 'Hugging Face LLM Course', 'https://huggingface.co/learn/llm-course', 'LLM & RAG', 'TODO', 0.00, 'Transformers, embeddings, tokenization, and practical LLM workflows.', FALSE),
((SELECT id FROM phases WHERE phase_number = 4), 'pgvector Docs', 'https://github.com/pgvector/pgvector', 'LLM & RAG', 'TODO', 0.00, 'Vector similarity search inside PostgreSQL with HNSW indexing.', FALSE),

((SELECT id FROM phases WHERE phase_number = 5), 'LangGraph Docs', 'https://langchain-ai.github.io/langgraph/', 'Agents', 'TODO', 0.00, 'Stateful, controllable agent orchestration and tool execution.', FALSE),
((SELECT id FROM phases WHERE phase_number = 5), 'MCP Spec', 'https://modelcontextprotocol.io/specification', 'Agents & Auth', 'TODO', 0.00, 'Model Context Protocol specification, capability negotiation, and auth.', FALSE),

((SELECT id FROM phases WHERE phase_number = 6), 'Engineering Portfolio & Outreach Playbook', 'https://www.techinterviewhandbook.org/resume/', 'Career', 'TODO', 0.00, 'Checklist for 3 pinned repos, 3 write-ups, and 10–15 targeted messages.', FALSE),

((SELECT id FROM phases WHERE phase_number = 7), 'AWS Cloud Practitioner (AWS Student Rewards)', 'https://aws.amazon.com/education/awseducate/', 'Side Track', 'TODO', 0.00, 'Optional side track: never schedule above DAW exams or core gates.', TRUE),
((SELECT id FROM phases WHERE phase_number = 7), 'GitHub Foundations (Free Voucher Only)', 'https://skills.github.com/', 'Side Track', 'TODO', 0.00, 'Optional side track: pursue only if student voucher is free.', TRUE);
