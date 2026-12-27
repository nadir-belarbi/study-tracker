-- Shift seeded study plan dates forward by one calendar year (2026-01-04..2026-10-10 -> 2027-01-04..2027-10-10).
-- Neither 2026 nor 2027 is a leap year, so adding 365 days preserves exact month/day alignment.
-- Uses plain PostgreSQL-compatible date arithmetic (date + integer).

UPDATE student_settings
SET summer_start_date = summer_start_date + 365,
    summer_end_date = summer_end_date + 365,
    plan_start_date = plan_start_date + 365,
    updated_at = CURRENT_TIMESTAMP
WHERE id = 1;

UPDATE study_weeks
SET start_date = start_date + 365,
    end_date = end_date + 365;
