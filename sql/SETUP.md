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
