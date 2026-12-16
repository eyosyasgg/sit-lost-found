-- =====================================================
-- SIT Campus Lost and Found System
-- N02: Accounts Database Schema
-- =====================================================

-- Create the application schema.
CREATE SCHEMA IF NOT EXISTS sit;


-- Create the accounts table.
CREATE TABLE IF NOT EXISTS sit.app_users (

    -- Common user information
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::TEXT,

    user_type VARCHAR(20) NOT NULL DEFAULT 'STUDENT',

    full_name VARCHAR(150) NOT NULL,

    email VARCHAR(255) NOT NULL UNIQUE,

    password_hash TEXT NOT NULL,

    phone VARCHAR(30) NOT NULL,

    telegram VARCHAR(100) NOT NULL,


    -- Student-specific information
    student_id VARCHAR(50) UNIQUE,

    dorm_block VARCHAR(100) DEFAULT 'Off-Campus',

    dorm_number INTEGER DEFAULT 0,


    -- Staff-specific information
    staff_role VARCHAR(100),

    can_approve_retrieval BOOLEAN NOT NULL DEFAULT FALSE,


    -- Allowed account types
    CONSTRAINT chk_app_users_type
        CHECK (user_type IN ('STUDENT', 'STAFF')),


    -- Email must be stored in lowercase.
    CONSTRAINT chk_app_users_email_lowercase
        CHECK (email = LOWER(email)),


    -- Student and staff account requirements.
    CONSTRAINT chk_app_users_account_details
        CHECK (

            (
                user_type = 'STUDENT'
                AND student_id IS NOT NULL
                AND dorm_block IS NOT NULL
                AND dorm_number IS NOT NULL
                AND dorm_number >= 0
                AND staff_role IS NULL
                AND can_approve_retrieval = FALSE
            )

            OR

            (
                user_type = 'STAFF'
                AND student_id IS NULL
                AND dorm_block IS NULL
                AND dorm_number IS NULL
                AND staff_role IS NOT NULL
                AND LENGTH(TRIM(staff_role)) > 0
            )

        )

);


-- =====================================================
-- End of N02 accounts schema
-- =====================================================