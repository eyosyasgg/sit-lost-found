# Integration checks

The combined JavaFX application was tested at `1d9d467` with JDK 27 targeting Java 17, JavaFX 17, PostgreSQL JDBC 42.7.15 and disposable PostgreSQL 18.7 databases. The build uses the merged sources directly.

| Area | Integrated commit |
|---|---|
| Accounts | `f5c27ca` |
| Staff and database | `53aaad2` |
| Feed and storage | `4bcc9d8` |
| Report forms and details | `0319722` |
| Shell and application adapters | `b11f42f` |

The merge uses the abstract User constructor from the accounts branch and immutable Staff approval from the database branch.

## Repeatable project checks

Run `scripts/test.sh` for a production build and model checks. Run `scripts/test-prep.sh` for registration validation, navigation, background work and session isolation. For a headless run, supply a compatible TestFX Monocle jar through `MONOCLE_JAR`.

## End-to-end checks

These passed using additional local test harnesses. The two scripts above do not run the database or full application scenarios. To repeat them, use a disposable database with fake records and follow [the setup guide](../sql/SETUP.md).

- Apply the four numbered SQL scripts in order with the restricted login created before grants. Repeat setup to verify existing tables and indexes are handled.
- Use the staff CLI to create staff with and without approval. Check duplicate email and password confirmation mismatch.
- Use `scripts/run.sh jdbc` to launch as `sit_app`. Check a short password, student registration, duplicate registration, incorrect password, login and profile.
- Create lost and found reports. Reject a malformed photo link. Force a failed insert on the disposable database and confirm the form retains the input for retry.
- Restart the application and verify both reports persist. Search by location and title, open details and filter by resolution status.
- Resolve as the original reporter and as approved staff. Verify denial for an unrelated student, staff without approval and a missing actor.
- Check all 16 report column types, subtype reconstruction, microsecond timestamps, newest-first ordering and ascending IDs for ties. Verify malformed and missing rows fail.
- Hold a row lock in one session and verify a second resolution waits, resumes and handles an already resolved report. Repeat concurrent resolution with two authorized actors.
- Confirm the runtime login cannot insert staff flags, set initial resolution, edit accounts or report titles, or delete records.

## Supabase

Read-only diagnostics on PostgreSQL 17.12 passed 28 column checks and 21 role and object checks from [verify.sql](../sql/verify.sql). The connection used `sit_app`. Those checks were read-only. The subsequent photo test used the live project as described below.

## Direct photo uploads

The live JavaFX test used a demo student and the private Supabase bucket. It submitted a lost report with a PNG and a found report with a JPEG, restarted the process, and checked both thumbnails and both detail images. The harness supplied the selected paths directly to the form. To check the native file dialog manually, choose a picture, remove it, then choose again and submit. Check that cancelling the dialog leaves the previous link unchanged.

The Storage checks verified that a temporary unlinked upload could be removed, public and missing-header reads failed, bucket listing returned no names, and an unreserved upload failed. The two labeled demo reports remain available for inspection.

## Shared campus client

On a clean profile, launch without arguments and verify the login fields are blank. Check registration, duplicate rejection, incorrect password, then sign in. Upload a JPEG and a PNG to separate reports using synthetic data. Restart, sign back in and check both photos. Confirm an unrelated student cannot resolve another account’s report. Resolve the test reports as their owner. Sign out and confirm the session can no longer fetch the feed. These actions write to the configured backend. Use a test deployment for repeated checks.

Run with `--demo` to verify offline access separately. No shared accounts or reports should appear in this mode.
