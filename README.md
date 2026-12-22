# SIT Campus Lost & Found

A JavaFX desktop app for students and staff at **Shaggar Institute of Technology**. Report a missing item, search the campus feed, and contact the person who found it.

## Download and run

**Java and JavaFX are included.** Download one archive and extract it completely. Keep the launcher, application files, and runtime together.

| Platform | Download | Launch |
|---|---|---|
| Windows x64 | [Windows ZIP · 88 MiB](https://github.com/eyosyasgg/sit-lost-found/releases/download/v1.0.0/SITLostFound-windows-x64.zip) | Select **Extract All**, open the `SITLostFound` folder, and double-click `SITLostFound.exe`. |
| Linux x64 with GTK 3 | [Linux tar.gz · 98 MiB](https://github.com/eyosyasgg/sit-lost-found/releases/download/v1.0.0/SITLostFound-linux-x64.tar.gz) | From the extraction directory, run `./SITLostFound/bin/SITLostFound`. |

[Release notes](https://github.com/eyosyasgg/sit-lost-found/releases/tag/v1.0.0) · [SHA-256 checksums](https://github.com/eyosyasgg/sit-lost-found/releases/download/v1.0.0/SHA256SUMS) · [All releases](https://github.com/eyosyasgg/sit-lost-found/releases)

These builds are unsigned. If your system blocks the app, use the [source instructions](#run-from-source) or ask your administrator.

<details>
<summary>Linux terminal commands</summary>

Run these commands in the directory containing the downloaded archive.

```sh
mkdir -p sit-lost-found
tar -xzf SITLostFound-linux-x64.tar.gz -C sit-lost-found
./sit-lost-found/SITLostFound/bin/SITLostFound
```

</details>

<details>
<summary>macOS development builds</summary>

Sign in to GitHub, open [Desktop packages](https://github.com/eyosyasgg/sit-lost-found/actions/workflows/desktop.yml) and select a successful run. Download the `macos-15` artifact for Apple silicon or `macos-15-intel` for Intel. Extract the outer ZIP and the archive inside, then open `SITLostFound.app`. If the artifact has expired, [build a package locally](#build-a-desktop-package).

</details>

## Try the offline demo

On first launch, select **Sign in** with the prefilled account. The demo includes **21 illustrated reports** and works without a database or internet connection. Use sample information. Changes reset when you close the app.

| Demo email | Demo password |
|---|---|
| `hana@example.invalid` | `campus-demo-1` |

![Offline feed showing lost and found reports with photos, search, category and status filters](docs/demo-feed.png)

1. **Browse reports.** Search for `Library` to find two open reports. Search matches titles, descriptions, and locations. Switch the status filter to **All** to include resolved cases.
2. **File a report.** Choose lost or found, enter the item details, and optionally attach a JPEG or PNG up to 5 MB or paste a photo link. You can flag a lost item as urgent. For a found item, add a drop-off location and a question you can ask the owner.
3. **Arrange a return.** Open a report for the reporter’s contact details. Verify ownership in person. The app lets the reporter or a staff member with retrieval approval mark the item as resolved.

## Connected mode

For shared, persistent reports, configure a trusted workstation with PostgreSQL. The desktop app connects directly to the database. Anyone with the database credentials can access shared data outside the UI. Keep credentials private and use an authenticated backend before distributing live access to untrusted clients.

1. Follow the [database setup guide](sql/SETUP.md) to create the tables, restricted `sit_app` role, grants and indexes. For Supabase, use the [session pooler](https://supabase.com/docs/guides/database/connecting-to-postgres) with the login `sit_app.<project-ref>`.
2. Copy the appropriate template to the location below. Create the parent directory if needed.

   | Installation | Template | Configuration file |
   |---|---|---|
   | Windows package | `config.example` | `%USERPROFILE%\SITLostFound\.env` |
   | Linux or macOS package | `config.example` | `~/SITLostFound/.env` |
   | Source checkout | [`.env.example`](.env.example) | `.env` in the repository root |

3. Fill in `DB_URL`, `DB_USER`, and `DB_PASSWORD`. The file uses Java properties syntax. Environment variables override file values. Keep the password out of the URL. Never share a configured `.env` or use an administrator login in the desktop app.
4. Restart the app and register a student account with a password of at least 12 characters. The demo login only works offline. Staff accounts are provisioned separately using the [staff CLI](core/staff/StaffProvisioner.java).

### Optional Supabase photo storage

Create a private bucket named `sit-report-photos`. Limit uploads to 5 MB and allow `image/jpeg` and `image/png`. After the four database scripts, run [05_report_photos.sql](sql/05_report_photos.sql) as the administrator. Set `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` for that project in your configuration file. Keep secret and service-role keys out of the app. Skip this step on standalone PostgreSQL and use photo links instead.

The app reserves a random object name for ten minutes, checks the image dimensions and type, and re-encodes the pixels without file metadata. Uploads appear in the feed and detail view. External links open only when clicked. Anyone with the publishable key and exact object path can also retrieve an image. Keep sensitive details and ownership answers out of photos. A failed save triggers cleanup, but an interrupted transfer can leave an unlinked file for the bucket administrator to review.

## Run from source

Use JDK 17 or later, JavaFX 17, Git and Bash. Set `JAVAFX_LIB` to your platform’s JavaFX SDK `lib` directory or place the JavaFX jars in `build/javafx17/`. The PostgreSQL JDBC driver is included in `lib/`.

```sh
git clone https://github.com/eyosyasgg/sit-lost-found.git
cd sit-lost-found
export JAVAFX_LIB="/path/to/javafx-sdk-17/lib"
scripts/run.sh
```

The app starts in demo mode when neither a configuration file nor `DB_URL` is present. To check a configured database connection without starting JavaFX, run `java -cp 'lib/*' core/model/Database.java`.

### Tests

| Command | Coverage |
|---|---|
| `scripts/test.sh` | Production build, student and report models, photo validation, offline demo and bundled resources |
| `scripts/test-prep.sh` | JavaFX registration, navigation, background work and sign-out |
| `scripts/run.sh prep` | Simplified in-memory fixture screens with `student@example.invalid` and `demo` |

For headless JavaFX tests, set `MONOCLE_JAR` to a compatible TestFX Monocle jar. Use `JAVA` and `JAVAC` to select a JDK. See the [integration checks](tests/INTEGRATION.md) for database and photo upload tests.

### Build a desktop package

Install a full JDK 21 with `jpackage`, Python 3.10 or later, and curl. Run `python3 scripts/package.py` on Linux or macOS, or `py -3 scripts/package.py` on Windows.

The [packaging script](scripts/package.py) verifies the checksum of the Azul Zulu 17 runtime with JavaFX, compiles the app, runs the model, photo and offline tests, and writes a native archive to `dist/`. The [GitHub workflow](.github/workflows/desktop.yml) builds on all four target systems.

## Project structure

| Package | Responsibility |
|---|---|
| [core.model](core/model) | Users, staff permissions, item types, validation, search and the JDBC connection |
| [core.accounts](core/accounts) | Registration, password hashing, sign-in, account storage and profile screens |
| [core.reports](core/reports) | Report storage, feed filters and Supabase photo transfers |
| [core.reportui](core/reportui) | Lost and found forms, details and photo display |
| [core.staff](core/staff) | Staff provisioning |
| [core.app](core/app) | Launchers, navigation, background operations, service adapters and offline demo |

### Object-oriented design

- **Abstraction and inheritance.** `Student` and `Staff` extend `User`. `LostItem` and `FoundItem` extend `Item`. The model classes are independent of JavaFX.
- **Polymorphism.** The feed works with `Item` objects. Each subtype supplies its own `getReportType()` and `getStatusSummary()`. Each user subtype implements `getDisplayBadge()`.
- **Encapsulation.** `Item.markAsResolved(User actor)` checks permissions before changing state. IDs and creation times stay fixed. Setters validate required fields.
- **Construction and composition.** A new report takes a snapshot of the reporter’s ID, name, and contact details. Overloaded constructors restore saved records or provide defaults such as off-campus residence.

## Team

**CS2010 · Object-Oriented Programming · Fall 2026 · Group 7**
Department of Artificial Intelligence, Shaggar Institute of Technology

| Name | Student ID | Contribution |
|---|---|---|
| Sarda Amin Kedir | SIT-ST-2029-00212 | Item model, resolution permissions, search, report repository and feed |
| Eman Ahmed Suliman | SIT-ST-2029-00031 | Student accounts, registration, authentication and profile screens |
| Natnael Dessalegn Eba | SIT-ST-2029-00091 | Staff model, provisioning, database schema and permissions |
| Elias Mengie Nigatie | SIT-ST-2029-00045 | Lost and found item types, report forms and detail screens |
| Eyosyas Guush Gebreweld | SIT-ST-2029-00123 | Shared user model, JDBC connection, app integration, photo uploads and desktop packaging |
