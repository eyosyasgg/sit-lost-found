# Integration checklist

## preview checks

Tested `e16230b` with Java 27 targeting 17, JavaFX 17.0.12, JDBC 42.7.15 and local PostgreSQL 18.7. The preview uses the pinned branches and local account and report handoffs listed in the README.

- Headless JavaFX passed registration, duplicate handling, login, profile, both report forms, failed save recovery, restart, details, resolution and sign-out.
- Disposable PostgreSQL passed staff provisioning, role checks, malformed rows and concurrent resolution.
- Supabase 17.12 passed read-only connection, column, index and permission checks. The live app workflow still needs a release check.

Repeat the release checks with the final team commits. Resolve the overlapping User and Staff changes when merging with main.

## Review each handoff

- [ ] Record the remote branch, exact commit, changed paths, test commands and results, and deferred checks.
- [ ] Compare the full branch with `4a01a85` and the owner's assignment. Run `git diff --check 4a01a85...<branch>` and review file ownership.
- [ ] Confirm shared constructor and callback signatures, schema columns and types, and permission assumptions. Keep feature fixes on the owner's branch until the review is resolved.
- [ ] Check that credentials, real campus records and scratch implementations are absent from production source and committed configuration.

## Assemble and wire

- [ ] Start the integration branch from verified `main`. Merge reviewed accounts first, then staff and database, report storage and feed, and report form and details.
- [x] Implement `core.app.SitApp` as the JavaFX entry point. Create the real repositories and service once per application, supply adapters to `AppShell`, pass JavaFX host services for photo links, and close the shell when the app stops.
- [x] Implement `AppPorts.Accounts` by delegating to `AccountService.signIn` and `registerStudent`. Map Eman's request records to the app callbacks, transferring ownership of each password array to the shell for clearing. Verify the real service's duplicate and invalid-input behavior against the shell messages.
- [x] Implement `AppPorts.Reports` by delegating to `ReportRepository.findAll`, `insert` and `resolve`. Preserve SQL failures and the authorization outcome so the shell can show the right result.
- [x] Implement the view adapters with `AccountView`, `FeedView`, `ReportForm` and `ReportDetails`. Bind each form's busy and message callbacks to that instance. Reuse the session feed so its selection can survive `setItems`.
- [ ] Run `scripts/build.sh` and `scripts/run.sh` with JavaFX 17. Compile the actual feature packages. Keep the pinned model copies and fixture launcher out of the production build.

## Verify disposable PostgreSQL

- [ ] Set up a fresh database from the reviewed database runbook. Apply `01_accounts.sql`, `02_reports.sql`, create the restricted `sit_app` login, then apply `03_runtime_grants.sql` and `04_indexes.sql`. Run `verify.sql` and repeat the setup on the disposable database.
- [ ] Run the actual app as `sit_app`. Use a separate administrator connection only to provision fake staff via `StaffProvisioner`. Check one staff member with retrieval approval and one without.
- [ ] Register a fake student, handle a duplicate registration, and check student and staff sign-in. Check that the real E02 hasher accepts each correct password and rejects a wrong password, and that credentials stay out of logs and UI. Include the CLI password confirmation and duplicate-email cases.
- [ ] File a lost and a found report and check defaults, subtype fields, photo validation, and reporter snapshots. Force one failed write and verify the form retains entered values. Restart the app and verify both saved rows appear.
- [ ] Browse, filter, open details, and refresh the feed. Verify selection by ID with the real feed view when the chosen report remains visible.
- [ ] Verify allowed resolution by the original reporter and approved staff, and denial for unrelated students, unapproved staff and unauthenticated requests. Exercise a repeated resolve and concurrent resolution attempts against one report. Inspect the persisted result and confirm resolution updates only `resolved`.
- [ ] Confirm the runtime login can read both tables, insert allowed student and report columns, and update only `reports.resolved`. Verify it cannot supply staff or approval fields, insert an already-resolved report, modify account details or delete rows.
- [ ] Sign out during delayed database work. Confirm completion callbacks for the ended session cannot repopulate the feed or change the next user's screen.

## Verify the target and release

- [ ] Record the exact tested SHA and Java, JavaFX, JDBC driver and PostgreSQL versions.
- [ ] On the agreed Supabase project, verify the session pooler connection, runtime grants, memberships, effective RLS policies, and permitted and denied operations with fake data. Record Supabase results separately from the local PostgreSQL run and label any unexecuted check.
- [ ] After review and end-to-end checks pass, merge the verified integration branch to `main`. Check the published SHA and include results and remaining limitations in the team handoff.
