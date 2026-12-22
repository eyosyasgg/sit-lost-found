-- =====================================================
-- SIT Campus Lost and Found System
-- N04: Runtime Application Permissions
-- =====================================================

BEGIN;
-- Remove previously assigned direct privileges.
REVOKE ALL PRIVILEGES ON SCHEMA sit FROM sit_app;

REVOKE ALL PRIVILEGES ON TABLE
    sit.app_users,
    sit.reports
FROM sit_app;

-- Allow the application role to access the sit schema.
GRANT USAGE ON SCHEMA sit TO sit_app;


-- Allow reading account and report records.
GRANT SELECT ON TABLE
    sit.app_users,
    sit.reports
TO sit_app;


-- Allow inserting student accounts only.
-- user_type, staff_role and can_approve_retrieval
-- are intentionally excluded.
GRANT INSERT (
    id,
    full_name,
    email,
    password_hash,
    phone,
    telegram,
    student_id,
    dorm_block,
    dorm_number
)
ON TABLE sit.app_users
TO sit_app;


-- Allow inserting reports, but not setting resolved.
GRANT INSERT (
    id,
    reporter_id,
    reporter_name,
    reporter_contact_info,
    report_type,
    title,
    description,
    category_tag,
    location,
    image_url,
    last_seen_time,
    urgent,
    dropoff_location,
    verification_question,
    created_at
)
ON TABLE sit.reports
TO sit_app;


-- Allow changing only the resolved column.
GRANT UPDATE (resolved)
ON TABLE sit.reports
TO sit_app;

COMMIT;

-- =====================================================
-- End of N04 runtime permissions
-- =====================================================
