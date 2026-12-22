-- =====================================================
-- SIT Campus Lost and Found System
-- N03: Reports Database Schema
-- =====================================================

BEGIN;

-- Create the application schema if it does not exist.
CREATE SCHEMA IF NOT EXISTS sit;


-- Create the reports table.
CREATE TABLE IF NOT EXISTS sit.reports (

    -- Common report information
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::TEXT,

    reporter_id TEXT NOT NULL,

    reporter_name TEXT NOT NULL,

    reporter_contact_info TEXT NOT NULL,

    report_type TEXT NOT NULL,

    title TEXT NOT NULL,

    description TEXT NOT NULL,

    category_tag TEXT NOT NULL,

    location TEXT NOT NULL,

    image_url TEXT,

    -- Lost item information
    last_seen_time TEXT,

    urgent BOOLEAN,

    -- Found item information
    dropoff_location TEXT,

    verification_question TEXT,

    -- Report status and creation time
    resolved BOOLEAN NOT NULL DEFAULT FALSE,

    created_at TIMESTAMP WITHOUT TIME ZONE
        NOT NULL DEFAULT CURRENT_TIMESTAMP,


    -- Only LOST and FOUND reports are allowed.
    CONSTRAINT chk_reports_type
        CHECK (report_type IN ('LOST', 'FOUND')),


    -- Ensure every report belongs to an existing user.
    CONSTRAINT fk_reports_reporter
        FOREIGN KEY (reporter_id)
        REFERENCES sit.app_users(id)
        ON DELETE RESTRICT,


    -- Validate the correct subtype fields.
    CONSTRAINT chk_reports_subtype
        CHECK (

            (
                report_type = 'LOST'
                AND last_seen_time IS NOT NULL
                AND urgent IS NOT NULL
                AND dropoff_location IS NULL
                AND verification_question IS NULL
            )

            OR

            (
                report_type = 'FOUND'
                AND last_seen_time IS NULL
                AND urgent IS NULL
                AND dropoff_location IS NOT NULL
            )

        )

);

COMMIT;

-- =====================================================
-- End of N03 reports schema
-- =====================================================
