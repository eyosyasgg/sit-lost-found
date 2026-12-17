# SIT Campus Lost and Found System

# Database Setup and Operator Runbook



## 1. Purpose



This document explains how to set up the PostgreSQL database, configure the restricted application role, execute the SQL scripts, verify permissions, and provision staff accounts.



Use a disposable database for testing. Do not use real campus identities or expose database credentials.



## 2. Requirements



Before starting, ensure that you have:



- PostgreSQL 17 or a compatible version.

- A disposable PostgreSQL database or Supabase project.

- PostgreSQL command-line tools (`psql`) for local setup.

- JDK 17 or later.

- The PostgreSQL JDBC driver in the project's `lib/` directory.

- The project source code and the required password-hashing implementation.



Keep administrator credentials separate from application credentials.



Never commit `.env` or database passwords to Git.



## 3. Database Roles



The system uses two database roles.



### 3.1 Administrator role



The administrator is responsible for:



- Creating database objects.

- Applying schema scripts.

- Creating and configuring the application role.

- Applying database permissions.

- Running database diagnostics.

- Provisioning staff accounts.



Administrator credentials must not be used by the running application.



### 3.2 Application role: sit\_app



The application uses the restricted `sit\_app` role.



It must have:



- LOGIN permission.

- NOINHERIT.

- NOSUPERUSER.

- NOCREATEDB.

- NOCREATEROLE.

- NOBYPASSRLS.

- No inherited administrator memberships.



Its permitted operations are defined in `sql/03\_runtime\_grants.sql`.



## 4. Create the Application Role



Connect to the target database using an administrator account.



Create the role:



```sql

CREATE ROLE sit\_app

&#x20;   WITH LOGIN

&#x20;   NOINHERIT

&#x20;   NOSUPERUSER

&#x20;   NOCREATEDB

&#x20;   NOCREATEROLE

&#x20;   NOREPLICATION

&#x20;   NOBYPASSRLS;

```



Create the role only once. If it already exists, inspect its attributes rather than attempting to create it again.



### Set the role password



For local PostgreSQL, use the interactive `psql` command:



```text

\\password sit\_app

```



Enter the password when prompted.



For Supabase, use the approved secure password-setting method for the project. Do not place the password in a migration file, shared SQL document, shell history, or committed code.



Use a strong, unique password.



### Verify the role



Run:



```sql

SELECT

&#x20;   rolname,

&#x20;   rolcanlogin,

&#x20;   rolsuper,

&#x20;   rolcreatedb,

&#x20;   rolcreaterole,

&#x20;   rolinherit,

&#x20;   rolbypassrls

FROM pg\_roles

WHERE rolname = 'sit\_app';

```



Expected:



- `rolcanlogin` = true

- `rolsuper` = false

- `rolcreatedb` = false

- `rolcreaterole` = false

- `rolinherit` = false

- `rolbypassrls` = false



Check role memberships:



```sql

SELECT

&#x20;   parent.rolname AS granted\_role

FROM pg\_auth\_members m

JOIN pg\_roles parent ON parent.oid = m.roleid

JOIN pg\_roles member ON member.oid = m.member

WHERE member.rolname = 'sit\_app';

```



Expected: no rows.



## 5. Database Setup Order



Use the administrator connection to apply the following scripts in order.



### Step 1: Accounts schema



File: `sql/01\_accounts.sql`



Creates `sit.app\_users`.



It defines:

- Student and staff account fields.

- Account-type constraints.

- Unique email and student ID requirements.

- Default approval permission.



### Step 2: Reports schema



File: `sql/02\_reports.sql`



Creates `sit.reports`.



It defines:

- Reporter foreign key.

- Reporter information.

- LOST and FOUND report fields.

- Subtype constraints.

- Resolution state and creation timestamp.



### Step 3: Create sit\_app



Complete the role-creation and password-setting procedure in Section 4.



The role must exist before applying the runtime grants.



### Step 4: Runtime permissions



File: `sql/03\_runtime\_grants.sql`



This script:

- Revokes previously assigned direct privileges on the relevant schema and tables.

- Grants schema USAGE.

- Grants SELECT on both tables.

- Grants INSERT on permitted student columns.

- Grants INSERT on permitted report columns, excluding `resolved`.

- Grants UPDATE on `reports.resolved` only.



It does not grant DELETE permissions or change permissions on the public schema.



### Step 5: Report indexes



File: `sql/04\_indexes.sql`



Creates:

- `idx\_reports\_reporter\_id`

- `idx\_reports\_created\_at\_id`



Both use `CREATE INDEX IF NOT EXISTS`.



### Step 6: Verify the installation



File: `sql/verify.sql`



This read-only script checks database objects and effective application permissions.



Investigate failed checks before declaring the database ready.



## 6. Local PostgreSQL Setup



Create a separate disposable database for testing.



Connect with an administrator account and run the scripts individually from the repository root:



```powershell

psql -X -v ON\_ERROR\_STOP=1 -U <admin\_user> -d sit\_lost\_found\_demo -f sql/01\_accounts.sql



psql -X -v ON\_ERROR\_STOP=1 -U <admin\_user> -d sit\_lost\_found\_demo -f sql/02\_reports.sql

```



Create `sit\_app` and set its password as described in Section 4.



Then continue:



```powershell

psql -X -v ON\_ERROR\_STOP=1 -U <admin\_user> -d sit\_lost\_found\_demo -f sql/03\_runtime\_grants.sql



psql -X -v ON\_ERROR\_STOP=1 -U <admin\_user> -d sit\_lost\_found\_demo -f sql/04\_indexes.sql



psql -X -v ON\_ERROR\_STOP=1 -U <admin\_user> -d sit\_lost\_found\_demo -f sql/verify.sql

```



Replace `<admin\_user>` with the actual administrator username.



Run each command separately. `ON\_ERROR\_STOP=1` stops script processing when an SQL error occurs.



The project's `Database.connect()` method requires SSL. Configure local PostgreSQL with compatible SSL settings before testing the Java application.



## 7. Supabase Setup



Open the Supabase project and select SQL Editor.



Use an administrator connection.



Execute the scripts individually in this order:



1\. `sql/01\_accounts.sql`

2\. `sql/02\_reports.sql`

3\. Create and configure `sit\_app`.

4\. `sql/03\_runtime\_grants.sql`

5\. `sql/04\_indexes.sql`

6\. `sql/verify.sql`



Check the result after each script.



Do not continue if a script fails.



### Supabase JDBC connection



Open the project's Connect settings and select the shared pooler in session mode.



Use the actual connection details supplied by Supabase.



For a custom role using the shared session pooler:



- Username format: `sit\_app.<project-ref>`

- Port: `5432`

- Database: the database supplied by Supabase.

- Host: the exact pooler host supplied by Supabase.



Do not construct or guess the pooler hostname.



The application connection must use SSL.



## 8. Application Database Configuration



The project's `Database.connect()` reads these settings:



- `DB\_URL`

- `DB\_USER`

- `DB\_PASSWORD`



They can come from the ignored `.env` file or environment variables.



Example configuration format:



```properties

DB\_URL=jdbc:postgresql://<pooler-host>:5432/postgres

DB\_USER=sit\_app.<project-ref>

DB\_PASSWORD=<private-runtime-password>

```



Replace all placeholders with the actual private connection details.



The `.env` file must remain local and must never be committed.



Environment variables override values in `.env`.



## 9. Staff Provisioning



Staff accounts are created by the designated database operator, not through public student registration.



The program is:



`core/staff/StaffProvisioner.java`



It requires an interactive terminal and requests:



- Full name.

- Email address.

- Phone number.

- Telegram username.

- Staff role.

- Explicit retrieval-approval choice.

- Password and confirmation.



The password is read without displaying it.



The program uses `PasswordHasher.hash()` and stores only the resulting hash.



The password character arrays are cleared after hashing.



Duplicate email errors are handled using SQLSTATE `23505`.



### Administrator credentials



Before running the provisioning program, configure the ignored `.env` file or environment variables with administrator database credentials.



The administrator must have permission to insert staff records.



Never use `sit\_app` credentials for staff provisioning.



### Compile the provisioning program



Run from the repository root:



```powershell

New-Item -ItemType Directory -Force out | Out-Null



javac -cp "lib/\*" -d out `

core/model/User.java `

core/model/Staff.java `

core/model/Database.java `

core/accounts/PasswordHasher.java `

core/staff/StaffProvisioner.java

```



The actual shared E01 `User.java` and E02 `PasswordHasher.java` implementations must be available before compilation.



### Run the program



```powershell

java -cp "out;lib/\*" core.staff.StaffProvisioner

```



Run it from an interactive terminal so `System.console()` is available.



After staff provisioning, restore the restricted `sit\_app` credentials for normal application use.



Never leave the application configured with administrator credentials.



## 10. Permission Verification



Run `sql/verify.sql` after applying the schema and runtime grants.



Expected permission results:



| Check | Expected |

|---|---|

| Runtime role exists | true |

| Schema exists | true |

| Accounts table exists | true |

| Reports table exists | true |

| Schema USAGE | true |

| SELECT on both tables | true |

| Permitted student INSERT columns | true |

| Staff INSERT privileges present | false |

| Account UPDATE privileges present | false |

| Account DELETE privilege present | false |

| Permitted report INSERT columns | true |

| Report resolved INSERT privilege present | false |

| Report resolved UPDATE | true |

| Other report UPDATE privileges present | false |

| Report DELETE privilege present | false |



Every check should have `passed = true`.



A missing role or table can cause checks to return NULL. Resolve missing objects before treating the installation as ready.



SQL grants and Row-Level Security policies are separate. Review applicable RLS policies independently. Do not disable RLS or grant BYPASSRLS merely to make a failed check pass.



## 11. Repeat Setup and Error Recovery



The schema and index scripts use `IF NOT EXISTS` where appropriate, and the permission script can be reapplied.



However, `IF NOT EXISTS` does not repair an existing table whose definition is incorrect.



If a script fails:



1\. Stop the setup process.

2\. Record the script name and error message.

3\. Check which objects and permissions were successfully applied.

4\. Correct the underlying issue.

5\. Ask Eyosyas to review unexpected schema or integration differences before retrying on a shared database.



Never use destructive DROP statements to force a reset.



Use a separate disposable database for repeat testing.



Do not run destructive reset commands against a shared or production Supabase project.



## 12. Final Operator Checklist



Before handing the database to the application team, confirm:



- \[ ] Both application tables exist.

- \[ ] Account and report constraints are present.

- \[ ] The `sit\_app` role exists.

- \[ ] The role has no administrator memberships.

- \[ ] Runtime grants have been applied.

- \[ ] Both report lookup indexes exist.

- \[ ] `sql/verify.sql` passes the expected checks.

- \[ ] RLS policies have been reviewed separately.

- \[ ] Staff provisioning uses administrator credentials.

- \[ ] The application uses restricted runtime credentials.

- \[ ] No credentials or real personal information are committed.



Record local PostgreSQL and Supabase results separately.



Do not report an unexecuted integration check as successful.



## 13. Important Project Files



| File | Purpose |

|---|---|

| `sql/01\_accounts.sql` | Accounts schema |

| `sql/02\_reports.sql` | Reports schema |

| `sql/03\_runtime\_grants.sql` | Runtime permissions |

| `sql/04\_indexes.sql` | Report lookup indexes |

| `sql/verify.sql` | Read-only diagnostics |

| `sql/SETUP.md` | Database operator runbook |

| `core/staff/StaffProvisioner.java` | Staff provisioning |

| `core/model/Database.java` | PostgreSQL JDBC connection |



End of database setup runbook.
## 14. Database Troubleshooting

This section helps operators identify connection, authentication,
schema, permission, and provider configuration problems.

### 14.1 Network and Connection Problems

If the database connection fails, check:

- Database hostname.
- Port number.
- Network availability.
- JDBC URL.
- SSL configuration.

Run the existing database connection check:

```powershell
java -cp "lib/*" core/model/Database.java
```

Expected successful result:

```text
PostgreSQL connection OK.
```

This confirms basic JDBC connectivity. It does not verify application permissions.

### 14.2 Authentication Problems

If PostgreSQL rejects the login, check:

- DB_USER is correct.
- DB_PASSWORD is correct.
- The database role exists.
- The role has LOGIN permission.
- The correct credentials are being used.

Use administrator credentials for administrative operations and `sit_app` credentials for normal application operations.

Never display passwords or include them in troubleshooting output.
### 14.3 Missing Schema or Tables

Common PostgreSQL errors:

| SQLSTATE | Meaning |
|---|---|
| 3F000 | Schema does not exist |
| 42P01 | Table does not exist |
| 42703 | Column does not exist |
| 42704 | Requested object does not exist |

Check whether the schema and tables exist:

```sql
SELECT
    to_regnamespace('sit') IS NOT NULL AS schema_exists,
    to_regclass('sit.app_users') IS NOT NULL AS accounts_exists,
    to_regclass('sit.reports') IS NOT NULL AS reports_exists;
```

If an object is missing, check whether the corresponding SQL script was successfully executed.

Preserve this setup order:

1. `01_accounts.sql`
2. `02_reports.sql`
3. Create and configure `sit_app`.
4. `03_runtime_grants.sql`
5. `04_indexes.sql`
6. `verify.sql`

### 14.4 Permission Problems

PostgreSQL error `42501` means insufficient privileges.

Run:

```sql
SELECT
    has_schema_privilege('sit_app', 'sit', 'USAGE') AS schema_usage,
    has_table_privilege('sit_app', 'sit.app_users', 'SELECT') AS accounts_read,
    has_table_privilege('sit_app', 'sit.reports', 'SELECT') AS reports_read,
    has_column_privilege('sit_app', 'sit.reports', 'resolved', 'UPDATE') AS resolve_permission;
```

Then execute `sql/verify.sql` to inspect all expected permissions.

If a check fails, inspect role memberships and runtime grants.

Do not solve permission errors by granting administrator privileges or disabling Row-Level Security.
### 14.5 PostgreSQL Driver Problems

If the JDBC driver cannot be found:

- Confirm the PostgreSQL JDBC JAR exists in `lib/`.
- Confirm the Java classpath includes `lib/*`.
- Confirm JDK is installed.
- Run commands from the project root directory.

Do not replace the shared driver without approval.

### 14.6 Supabase Connection Problems

When using Supabase:

1. Open the project dashboard.
2. Check database availability.
3. Open Connect settings.
4. Verify the hostname and port.
5. Confirm the correct connection mode.
6. Check the username and SSL configuration.
7. Repeat the database connectivity check.

Use the Supabase Session Pooler details documented in Section 7.

Never guess connection details or expose database credentials.

### 14.7 Duplicate Staff Email

The staff provisioning program handles PostgreSQL SQLSTATE `23505`.

The expected message is:

`A staff account with that email already exists.`

Check the email and confirm whether the account was already created.

Never expose password hashes or account records in error messages.

### 14.8 When to Request Help

Contact Eyosyas when:

- A shared database schema appears incorrect.
- A migration fails unexpectedly.
- Runtime permission checks fail.
- Supabase behaves differently from local PostgreSQL.
- Connection problems continue after checking the provider settings.
- A proposed repair could affect another team member's work.

Provide the script name, error message, SQLSTATE, database environment, and relevant diagnostic results.

Never share passwords, password hashes, or real user records.

Do not use destructive reset commands to bypass errors.
## 15. Final Database Handoff

This section provides the final checklist for preparing the
disposable demonstration database and handing it over for review.

### 15.1 Clean Demonstration Setup

Before testing:

1. Use a separate disposable PostgreSQL database.
2. Confirm that the required database schema is available.
3. Apply the SQL scripts in the documented order.
4. Create and configure the restricted sit_app role.
5. Apply runtime permissions and report indexes.
6. Run sql/verify.sql.
7. Investigate all failed checks before continuing.

Use fake campus identities and demonstration information only.

Create demonstration student accounts through the application
and demonstration staff accounts through StaffProvisioner.

Do not insert demonstration records into migration scripts.

### 15.2 Administrator and Runtime Responsibilities

| Operation | Responsible role |
|---|---|
| Create application schema | Administrator |
| Create accounts and reports tables | Administrator |
| Create sit_app | Administrator |
| Apply runtime grants | Administrator |
| Create report indexes | Administrator |
| Run database verification | Administrator |
| Provision staff accounts | Administrator |
| Register student accounts | sit_app |
| Insert reports | sit_app |
| Resolve reports | sit_app |

The application must use sit_app for normal operations.

Administrator credentials must not remain configured
for normal application use.

### 15.3 Repeatable Setup

The SQL scripts are designed to support safe repeated setup
where their existing definitions are compatible.

If setup is interrupted:

1. Stop execution after an error.
2. Identify which script failed.
3. Check the existing schema and database objects.
4. Run the relevant read-only diagnostics.
5. Correct the problem before retrying.
6. Ask Eyosyas to review unexpected schema differences.

Do not use DROP statements or destructive reset commands.

Remember that IF NOT EXISTS does not automatically repair
an existing table with an incorrect definition.

### 15.4 Final SQL Readiness Check

The verification script is:

`sql/verify.sql`

Run it against the disposable demonstration database
from the repository root:

```powershell
$AdminUser = "your_admin_role"
$DemoDatabase = "sit_lost_found_demo"

psql -X -v ON_ERROR_STOP=1 -U $AdminUser -d $DemoDatabase -f sql/verify.sql
```

Check that all expected schema and permission checks pass.

Retain the diagnostic results as evidence.

Do not include account records, password hashes, database passwords, or other secrets in the evidence.

### 15.5 Handoff Evidence

Record the following information for Eyosyas:

- Git branch and final commit SHA.
- SQL scripts created and their execution order.
- Database environment used for testing.
- Schema and index verification results.
- Runtime permission verification results.
- Staff provisioning test results.
- Remaining integration checks.
- Problems requiring further review.

Clearly distinguish successful local tests from live PostgreSQL and Supabase integration tests.

Never report an unexecuted test as successful.

### 15.6 Final Review Before Shared Database Changes

Before applying new or corrective SQL changes to a shared Supabase database, send the proposed changes and relevant diagnostic evidence to Eyosyas for review.

Wait for his review before applying those changes.

If the database is partially configured or a permission check fails, preserve the existing evidence and report the issue.

Do not bypass database restrictions to force a successful test.

### 15.7 Final Handoff Status

The database setup work is ready for integration review when:

- The required schema scripts are available.
- The report indexes are available.
- Runtime grants are documented.
- Verification queries are available.
- Staff provisioning instructions are documented.
- Setup and troubleshooting procedures are complete.
- Remaining unverified integration checks are clearly identified.

End of final database handoff.