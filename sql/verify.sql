-- =====================================================
-- SIT Campus Lost and Found System
-- N06: Database Schema and Role Diagnostics
-- Updated: Expected TEXT types and security checks
-- =====================================================

-- READ-ONLY VERIFICATION SCRIPT.
-- Does not read application records or secrets.


-- =====================================================
-- PART 1: REQUIRED COLUMN AND TYPE VERIFICATION
-- =====================================================
-- These results appear BEFORE permission checks.
-- Missing columns are explicitly reported.

WITH expected_columns (
    table_name,
    column_name,
    expected_type
) AS (

    VALUES
        ('app_users', 'id', 'text'),
        ('app_users', 'user_type', 'text'),
        ('app_users', 'full_name', 'text'),
        ('app_users', 'email', 'text'),
        ('app_users', 'password_hash', 'text'),
        ('app_users', 'phone', 'text'),
        ('app_users', 'telegram', 'text'),
        ('app_users', 'student_id', 'text'),
        ('app_users', 'dorm_block', 'text'),
        ('app_users', 'dorm_number', 'integer'),
        ('app_users', 'staff_role', 'text'),
        ('app_users', 'can_approve_retrieval', 'boolean'),

        ('reports', 'id', 'text'),
        ('reports', 'reporter_id', 'text'),
        ('reports', 'reporter_name', 'text'),
        ('reports', 'reporter_contact_info', 'text'),
        ('reports', 'report_type', 'text'),
        ('reports', 'title', 'text'),
        ('reports', 'description', 'text'),
        ('reports', 'category_tag', 'text'),
        ('reports', 'location', 'text'),
        ('reports', 'image_url', 'text'),
        ('reports', 'last_seen_time', 'text'),
        ('reports', 'urgent', 'boolean'),
        ('reports', 'dropoff_location', 'text'),
        ('reports', 'verification_question', 'text'),
        ('reports', 'resolved', 'boolean'),
        ('reports', 'created_at', 'timestamp without time zone')
)

SELECT
    e.table_name,
    e.column_name,
    e.expected_type,
    c.data_type AS actual_type,

    CASE
        WHEN c.column_name IS NULL
            THEN 'MISSING COLUMN'
        WHEN c.data_type <> e.expected_type
            THEN 'TYPE MISMATCH'
        ELSE 'OK'
    END AS status

FROM expected_columns e

LEFT JOIN information_schema.columns c
    ON c.table_schema = 'sit'
    AND c.table_name = e.table_name
    AND c.column_name = e.column_name

ORDER BY e.table_name, e.column_name;


-- =====================================================
-- PART 2: ROLE AND OBJECT VERIFICATION
-- =====================================================

WITH objects AS (

    SELECT
        (SELECT oid
         FROM pg_roles
         WHERE rolname = 'sit_app') AS role_oid,

        (SELECT oid
         FROM pg_namespace
         WHERE nspname = 'sit') AS schema_oid,

        to_regclass('sit.app_users') AS app_users_oid,

        to_regclass('sit.reports') AS reports_oid
),

checks AS (

    -- Role and object existence

    SELECT
        'runtime_role_exists' AS check_name,
        role_oid IS NOT NULL AS actual_result,
        TRUE AS expected_result
    FROM objects

    UNION ALL

    SELECT
        'sit_schema_exists',
        schema_oid IS NOT NULL,
        TRUE
    FROM objects

    UNION ALL

    SELECT
        'app_users_table_exists',
        app_users_oid IS NOT NULL,
        TRUE
    FROM objects

    UNION ALL

    SELECT
        'reports_table_exists',
        reports_oid IS NOT NULL,
        TRUE
    FROM objects


    -- Schema permissions

    UNION ALL

    SELECT
        'sit_schema_usage',
        CASE
            WHEN role_oid IS NULL OR schema_oid IS NULL
                THEN NULL
            ELSE has_schema_privilege(
                role_oid, schema_oid, 'USAGE'
            )
        END,
        TRUE
    FROM objects

    UNION ALL

    SELECT
        'sit_schema_create_privilege_present',
        CASE
            WHEN role_oid IS NULL OR schema_oid IS NULL
                THEN NULL
            ELSE has_schema_privilege(
                role_oid, schema_oid, 'CREATE'
            )
        END,
        FALSE
    FROM objects


    -- Account table SELECT

    UNION ALL

    SELECT
        'app_users_select',
        CASE
            WHEN role_oid IS NULL OR app_users_oid IS NULL
                THEN NULL
            ELSE has_table_privilege(
                role_oid, app_users_oid, 'SELECT'
            )
        END,
        TRUE
    FROM objects


    -- Reports table SELECT

    UNION ALL

    SELECT
        'reports_select',
        CASE
            WHEN role_oid IS NULL OR reports_oid IS NULL
                THEN NULL
            ELSE has_table_privilege(
                role_oid, reports_oid, 'SELECT'
            )
        END,
        TRUE
    FROM objects


    -- Unexpected table-level privileges on app_users must be denied

    UNION ALL

    SELECT
        'app_users_unexpected_table_privileges_present',

        CASE
            WHEN role_oid IS NULL OR app_users_oid IS NULL
                THEN NULL
            ELSE
                has_table_privilege(role_oid, app_users_oid, 'INSERT')
                OR has_table_privilege(role_oid, app_users_oid, 'UPDATE')
                OR has_table_privilege(role_oid, app_users_oid, 'REFERENCES')
                OR has_table_privilege(role_oid, app_users_oid, 'TRIGGER')
        END,

        FALSE
    FROM objects


    -- Unexpected table-level privileges on reports must be denied

    UNION ALL

    SELECT
        'reports_unexpected_table_privileges_present',

        CASE
            WHEN role_oid IS NULL OR reports_oid IS NULL
                THEN NULL
            ELSE
                has_table_privilege(role_oid, reports_oid, 'INSERT')
                OR has_table_privilege(role_oid, reports_oid, 'UPDATE')
                OR has_table_privilege(role_oid, reports_oid, 'REFERENCES')
                OR has_table_privilege(role_oid, reports_oid, 'TRIGGER')
        END,

        FALSE
    FROM objects
    -- Student account INSERT permissions

    UNION ALL

    SELECT
        'student_insert_columns_allowed',

        CASE
            WHEN role_oid IS NULL OR app_users_oid IS NULL
                THEN NULL

            WHEN EXISTS (
                SELECT 1
                FROM information_schema.columns
                WHERE table_schema = 'sit'
                  AND table_name = 'app_users'
                  AND column_name IN (
                      'id', 'full_name', 'email',
                      'password_hash', 'phone', 'telegram',
                      'student_id', 'dorm_block', 'dorm_number'
                  )
                GROUP BY table_name
                HAVING COUNT(*) <> 9
            )
                THEN NULL

            ELSE (
                SELECT bool_and(
                    has_column_privilege(
                        objects.role_oid,
                        objects.app_users_oid,
                        columns.column_name,
                        'INSERT'
                    )
                )
                FROM (
                    VALUES
                        ('id'),
                        ('full_name'),
                        ('email'),
                        ('password_hash'),
                        ('phone'),
                        ('telegram'),
                        ('student_id'),
                        ('dorm_block'),
                        ('dorm_number')
                ) AS columns(column_name)
            )
        END,

        TRUE
    FROM objects


    -- Staff account INSERT must be denied

    UNION ALL

    SELECT
        'staff_insert_privileges_present',

        CASE
            WHEN role_oid IS NULL OR app_users_oid IS NULL
                THEN NULL

            WHEN EXISTS (
                SELECT 1
                FROM (
                    VALUES
                        ('user_type'),
                        ('staff_role'),
                        ('can_approve_retrieval')
                ) AS required_columns(column_name)
                WHERE NOT EXISTS (
                    SELECT 1
                    FROM information_schema.columns c
                    WHERE c.table_schema = 'sit'
                      AND c.table_name = 'app_users'
                      AND c.column_name =
                          required_columns.column_name
                )
            )
                THEN NULL

            ELSE (
                SELECT bool_or(
                    has_column_privilege(
                        objects.role_oid,
                        objects.app_users_oid,
                        columns.column_name,
                        'INSERT'
                    )
                )
                FROM (
                    VALUES
                        ('user_type'),
                        ('staff_role'),
                        ('can_approve_retrieval')
                ) AS columns(column_name)
            )
        END,

        FALSE
    FROM objects


    -- Account UPDATE must be denied

    UNION ALL

    SELECT
        'account_update_privileges_present',

        CASE
            WHEN role_oid IS NULL OR app_users_oid IS NULL
                THEN NULL
                        WHEN (
                SELECT COUNT(*)
                FROM information_schema.columns
                WHERE table_schema = 'sit'
                  AND table_name = 'app_users'
                  AND column_name IN (
                      'id',
                      'user_type',
                      'full_name',
                      'email',
                      'password_hash',
                      'phone',
                      'telegram',
                      'student_id',
                      'dorm_block',
                      'dorm_number',
                      'staff_role',
                      'can_approve_retrieval'
                  )
            ) <> 12
THEN NULL
            ELSE
                has_table_privilege(
                    role_oid, app_users_oid, 'UPDATE'
                )
                OR (
                    SELECT bool_or(
                        has_column_privilege(
                            objects.role_oid,
                            objects.app_users_oid,
                            columns.column_name,
                            'UPDATE'
                        )
                    )
                    FROM (
                        VALUES
                            ('id'),
                            ('user_type'),
                            ('full_name'),
                            ('email'),
                            ('password_hash'),
                            ('phone'),
                            ('telegram'),
                            ('student_id'),
                            ('dorm_block'),
                            ('dorm_number'),
                            ('staff_role'),
                            ('can_approve_retrieval')
                    ) AS columns(column_name)
                )
        END,

        FALSE
    FROM objects


    -- Account DELETE must be denied

    UNION ALL

    SELECT
        'account_delete_privilege_present',

        CASE
            WHEN role_oid IS NULL OR app_users_oid IS NULL
                THEN NULL
            ELSE has_table_privilege(
                role_oid, app_users_oid, 'DELETE'
            )
        END,

        FALSE
    FROM objects


    -- Account TRUNCATE must be denied

    UNION ALL

    SELECT
        'app_users_truncate_privilege_present',

        CASE
            WHEN role_oid IS NULL OR app_users_oid IS NULL
                THEN NULL
            ELSE has_table_privilege(
                role_oid, app_users_oid, 'TRUNCATE'
            )
        END,

        FALSE
    FROM objects


    -- Report INSERT permissions

    UNION ALL

    SELECT
        'report_insert_columns_allowed',

        CASE
            WHEN role_oid IS NULL OR reports_oid IS NULL
                THEN NULL

                        WHEN (
                SELECT COUNT(*)
                FROM information_schema.columns
                WHERE table_schema = 'sit'
                  AND table_name = 'reports'
                  AND column_name IN (
                      'id',
                      'reporter_id',
                      'reporter_name',
                      'reporter_contact_info',
                      'report_type',
                      'title',
                      'description',
                      'category_tag',
                      'location',
                      'image_url',
                      'last_seen_time',
                      'urgent',
                      'dropoff_location',
                      'verification_question',
                      'created_at'
                  )
            ) <> 15
                THEN NULL
            ELSE (
                SELECT bool_and(
                    has_column_privilege(
                        objects.role_oid,
                        objects.reports_oid,
                        columns.column_name,
                        'INSERT'
                    )
                )
                FROM (
                    VALUES
                        ('id'),
                        ('reporter_id'),
                        ('reporter_name'),
                        ('reporter_contact_info'),
                        ('report_type'),
                        ('title'),
                        ('description'),
                        ('category_tag'),
                        ('location'),
                        ('image_url'),
                        ('last_seen_time'),
                        ('urgent'),
                        ('dropoff_location'),
                        ('verification_question'),
                        ('created_at')
                ) AS columns(column_name)
            )
        END,

        TRUE
    FROM objects


    -- Report resolved INSERT must be denied

    UNION ALL

    SELECT
        'report_resolved_insert_privilege_present',

        CASE
            WHEN role_oid IS NULL OR reports_oid IS NULL
                THEN NULL

            WHEN NOT EXISTS (
                SELECT 1
                FROM information_schema.columns
                WHERE table_schema = 'sit'
                  AND table_name = 'reports'
                  AND column_name = 'resolved'
            )
                THEN NULL

            ELSE has_column_privilege(
                role_oid, reports_oid, 'resolved', 'INSERT'
            )
        END,

        FALSE
    FROM objects


    -- Report resolved UPDATE must be allowed

    UNION ALL

    SELECT
        'report_resolved_update',

        CASE
            WHEN role_oid IS NULL OR reports_oid IS NULL
                THEN NULL

            WHEN NOT EXISTS (
                SELECT 1
                FROM information_schema.columns
                WHERE table_schema = 'sit'
                  AND table_name = 'reports'
                  AND column_name = 'resolved'
            )
                THEN NULL

            ELSE has_column_privilege(
                role_oid, reports_oid, 'resolved', 'UPDATE'
            )
        END,

        TRUE
    FROM objects


    -- Other report UPDATE permissions must be denied

    UNION ALL

    SELECT
        'other_report_update_privileges_present',

        CASE
            WHEN role_oid IS NULL OR reports_oid IS NULL
                THEN NULL

                        WHEN (
                SELECT COUNT(*)
                FROM information_schema.columns
                WHERE table_schema = 'sit'
                  AND table_name = 'reports'
                  AND column_name IN (
                      'id',
                      'reporter_id',
                      'reporter_name',
                      'reporter_contact_info',
                      'report_type',
                      'title',
                      'description',
                      'category_tag',
                      'location',
                      'image_url',
                      'last_seen_time',
                      'urgent',
                      'dropoff_location',
                      'verification_question',
                      'created_at'
                  )
            ) <> 15
                THEN NULL
            ELSE
                has_table_privilege(
                    role_oid, reports_oid, 'UPDATE'
                )
                OR (
                    SELECT bool_or(
                        has_column_privilege(
                            objects.role_oid,
                            objects.reports_oid,
                            columns.column_name,
                            'UPDATE'
                        )
                    )
                    FROM (
                        VALUES
                            ('id'),
                            ('reporter_id'),
                            ('reporter_name'),
                            ('reporter_contact_info'),
                            ('report_type'),
                            ('title'),
                            ('description'),
                            ('category_tag'),
                            ('location'),
                            ('image_url'),
                            ('last_seen_time'),
                            ('urgent'),
                            ('dropoff_location'),
                            ('verification_question'),
                            ('created_at')
                    ) AS columns(column_name)
                )
        END,

        FALSE
    FROM objects


    -- Report DELETE must be denied

    UNION ALL

    SELECT
        'report_delete_privilege_present',

        CASE
            WHEN role_oid IS NULL OR reports_oid IS NULL
                THEN NULL
            ELSE has_table_privilege(
                role_oid, reports_oid, 'DELETE'
            )
        END,

        FALSE
    FROM objects


    -- Report TRUNCATE must be denied

    UNION ALL

    SELECT
        'reports_truncate_privilege_present',

        CASE
            WHEN role_oid IS NULL OR reports_oid IS NULL
                THEN NULL
            ELSE has_table_privilege(
                role_oid, reports_oid, 'TRUNCATE'
            )
        END,

        FALSE
    FROM objects
)

-- Display permission diagnostic results.

SELECT
    check_name,
    actual_result,
    expected_result,
    actual_result IS NOT DISTINCT FROM expected_result AS passed
FROM checks
ORDER BY check_name;


-- =====================================================
-- END OF READ-ONLY DATABASE VERIFICATION
-- =====================================================