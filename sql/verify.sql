-- =====================================================
-- SIT Campus Lost and Found System
-- N06: Database Schema and Role Diagnostics
-- =====================================================

-- This script is READ-ONLY.
-- It checks schema objects and effective permissions.
-- It does not read application records or secrets.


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

    -- =============================================
    -- Check role and database objects
    -- =============================================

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


    -- =============================================
    -- Check schema and read permissions
    -- =============================================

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


    -- =============================================
    -- Check permitted student account INSERT fields
    -- =============================================

    UNION ALL

    SELECT
        'student_insert_columns_allowed',

        CASE
            WHEN role_oid IS NULL OR app_users_oid IS NULL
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


    -- =============================================
    -- Check forbidden staff account INSERT fields
    -- =============================================

    UNION ALL

    SELECT
        'staff_insert_privileges_present',

        CASE
            WHEN role_oid IS NULL OR app_users_oid IS NULL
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


    -- =============================================
    -- Check account UPDATE permissions
    -- =============================================

    UNION ALL

    SELECT
        'account_update_privileges_present',

        CASE
            WHEN role_oid IS NULL OR app_users_oid IS NULL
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


    -- =============================================
    -- Check account DELETE permissions
    -- =============================================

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


    -- =============================================
    -- Check permitted report INSERT fields
    -- =============================================

    UNION ALL

    SELECT
        'report_insert_columns_allowed',

        CASE
            WHEN role_oid IS NULL OR reports_oid IS NULL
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


    -- =============================================
    -- Check that resolved cannot be inserted
    -- =============================================

    UNION ALL

    SELECT
        'report_resolved_insert_privilege_present',

        CASE
            WHEN role_oid IS NULL OR reports_oid IS NULL
                THEN NULL
            ELSE has_column_privilege(
                role_oid, reports_oid, 'resolved', 'INSERT'
            )
        END,

        FALSE
    FROM objects


    -- =============================================
    -- Check that only resolved can be updated
    -- =============================================

    UNION ALL

    SELECT
        'report_resolved_update',

        CASE
            WHEN role_oid IS NULL OR reports_oid IS NULL
                THEN NULL
            ELSE has_column_privilege(
                role_oid, reports_oid, 'resolved', 'UPDATE'
            )
        END,

        TRUE
    FROM objects

    UNION ALL

    SELECT
        'other_report_update_privileges_present',

        CASE
            WHEN role_oid IS NULL OR reports_oid IS NULL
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


    -- =============================================
    -- Check report DELETE permissions
    -- =============================================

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
)

-- =============================================
-- Display diagnostic results
-- =============================================

SELECT
    check_name,
    actual_result,
    expected_result,
    actual_result IS NOT DISTINCT FROM expected_result AS passed
FROM checks
ORDER BY check_name;
-- =====================================================
-- N09: Required Schema Column and Type Verification
-- =====================================================

WITH expected_columns (
    table_name,
    column_name,
    expected_type
) AS (

    VALUES
        ('app_users', 'id', 'text'),
        ('app_users', 'user_type', 'character varying'),
        ('app_users', 'full_name', 'character varying'),
        ('app_users', 'email', 'character varying'),
        ('app_users', 'password_hash', 'text'),
        ('app_users', 'phone', 'character varying'),
        ('app_users', 'telegram', 'character varying'),
        ('app_users', 'student_id', 'character varying'),
        ('app_users', 'dorm_block', 'character varying'),
        ('app_users', 'dorm_number', 'integer'),
        ('app_users', 'staff_role', 'character varying'),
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