# CareRelay

**CareRelay** is a local Java 17 / JavaFX desktop application for coordinating clinician-provided care instructions and follow-up tasks between a patient, family caregiver, clinician, and care coordinator.

> **DEMO DATA — FICTIONAL RECORDS ONLY:** CareRelay is a portfolio demonstration project. It contains no real patient, clinician, clinic, or medication records. It does **not** provide clinical advice, diagnoses, treatment recommendations, dosage calculations, real authentication, or external clinic integrations.

![CareRelay overview with fictional demo records](docs/screenshots/overview.png)

## Key Features

1. **Care Overview** — Live counts computed from SQLite (open follow-ups, overdue follow-ups, pending care-plan acknowledgements, open handoffs, confirmed follow-ups), grouped "Needs attention" cards (one card per person for pending care-plan acknowledgements, plus medication handoffs and follow-ups), recent coordination activity, upcoming follow-ups, and an opt-in first-run demo loader.
2. **People & Care Circles** — Searchable fictional directory, neutral coordination context (preferred contact method, language, contact window, accessibility/logistics note), care-circle member management, and record-access summary.
3. **Care Plan Workspace** — Versioned clinician-provided instructions (`Daily Support`, `Appointments`, `Contacts`, `Additional Notes`), preserved prior versions, line-by-line version diff comparison, and per-member acknowledgements. New care-circle members receive a pending slot on the current plan without modifying historical versions. Matching demo roles can acknowledge receipt; a Coordinator can explicitly record a receipt on behalf of another member with a required note.
4. **Medication Handoffs** — Verbatim prior-to-updated instruction handoff tracking with strict status workflow (`Received` → `Needs Review` / `Clarification Requested` → `Acknowledged` → `Shared With Home`), coordination notes, disabled-button tooltips explaining workflow gates, and clinician-confirmation reminders.
5. **Follow-up Coordination** — 7-day due strip, Task Board (with horizontal scrolling on narrower laptop screens and a Cancelled column when present) / Upcoming List toggle, owner reassignment, outreach timeline, derived overdue indicators, an Upcoming List that excludes completed/cancelled tasks, a Reopen action for cancelled tasks, and enforced transitions (`Needs Scheduling` → `Contact in Progress` → `Confirmed` → `Completed` / `Cancelled`).
6. **Activity History** — Append-only, read-only chronological audit trail with person, event type, date range, and text search filters, immutable metadata inspector, and CSV export with fictional-data notices and formula-injection escaping.
7. **Sharing & Permissions** — Local role simulation (`Patient`, `Caregiver`, `Clinician`, `Care Coordinator`), editable care-circle permission matrix enforced in the service layer, permission-change auditing, and Coordinator-only fictional profile clearing. Clearing removes demo profiles and their dependent records, preserves non-demo profiles, and retains the audit trail.

## Strict Technology Stack

- **Language:** Java 17 (no JavaScript, TypeScript, Python, Node.js, HTML, CSS files, or FXML)
- **UI:** JavaFX 17.0.12 (all layouts and inline styles created programmatically in Java)
- **Build:** Apache Maven
- **Persistence:** SQLite via `sqlite-jdbc` 3.46.1.0 (`PreparedStatement` + `ThreadLocal` transactions)
- **Tests:** JUnit 5.10.3

## Prerequisites

- JDK 17
- Internet access for the first build to download Maven and dependencies. The running app remains offline.
- The included Maven wrapper downloads Maven 3.9.9; a separate Maven installation is optional.

## Build, Test, and Run

On Windows, from the project folder:

```powershell
.\mvnw.cmd clean verify
.\mvnw.cmd javafx:run
```

On macOS/Linux:

```bash
sh ./mvnw clean verify
sh ./mvnw javafx:run
```

Set `JAVA_HOME` to a **JDK 17** installation if Java is not on your path. Maven resolves JavaFX and SQLite automatically; a separate JavaFX SDK is unnecessary. The standard Maven commands `mvn clean verify` and `mvn javafx:run` also work if Maven is installed.

The build creates a standard library JAR under `target/`; it is not a bundled installer or a standalone `java -jar` application. Launch using `javafx:run` above.

The UI test opens a real JavaFX window. On a headless Linux host use `xvfb-run -a sh ./mvnw clean verify` with Xvfb and GTK installed. GitHub CI is configured to use a virtual display.

## Local Data Location

- Default database file: `~/.carerelay/carerelay.db` (`%USERPROFILE%\.carerelay\carerelay.db` on Windows)
- Override directory via JVM property: `-Dcarerelay.data.dir=<path>`
- All records remain strictly local. The application makes zero network calls.

## Reviewer Demo Walkthrough

1. Launch with `mvn javafx:run`. On an empty workspace, click **Load Fictional Demo Data** on **Care Overview** (or in **Sharing & Permissions**).
2. Inspect **Care Overview**: confirm counts and distinct "Needs attention" cards (Evelyn's pending acknowledgements grouped into one card, plus Medication Handoff and Follow-up cards).
3. Open **People & Circles**, search by name, inspect a care circle, and edit neutral coordination context.
4. Open **Care Plans**, select Evelyn Carter, compare `v1 → v2` in the diff panel, create a new version, and record an acknowledgement.
5. Open **Medication Handoffs**, request clarification with a note on an open handoff, acknowledge receipt, and mark it **Shared With Home**.
6. Open **Follow-ups**, toggle **Task board** / **Upcoming list**, log outreach, confirm a follow-up, and mark it completed. Resize the window to `1024×680` to verify wrapping and horizontal scroll without clipped cards.
7. Cancel an open follow-up, inspect the Cancelled column, then use **Reopen follow-up**. Switch the local simulated role in the top bar to **Patient** and confirm restricted actions (editing plans, creating follow-ups, editing permissions) are blocked by the service layer with clear error dialogs. Switch back to **Care Coordinator**.
8. Open **Activity History**, filter by person/event type, inspect immutable before/after references, and export filtered CSV (marked `DEMO DATA / FICTIONAL RECORDS ONLY`).
9. Restart `mvn javafx:run` and verify all saved changes persisted in SQLite.

## Permission and acknowledgement behavior

- Reads require both profile visibility and visibility of the requested record type. Lists, details, overview counts, activity history, and CSV exports apply these rules; switching roles removes stale details.
- Edit, acknowledge, and coordinate actions also require visibility. Disabled workflow buttons explain their gates; service checks remain authoritative.
- Role simulation represents a role, not an authenticated individual. Multiple members sharing a role are not individually authenticated. Only the Coordinator can record another role's acknowledgement on behalf of that member, and the receipt note and recording actor are retained.
- Workspace profile creation, demo loading, and fictional-profile clearing require the Coordinator role. Demo loading is opt-in and only available in an empty profile workspace.
- Clearing fictional profiles does not erase audit history. Archived events for removed profiles are visible only to the Coordinator. No patient or clinic data should be entered.

## Automated Tests

Tests use isolated `@TempDir` SQLite databases and never touch your local `~/.carerelay` data:

The suite contains **19 tests**, using temporary databases:

- `CareRelayCoreTest` (10): versioning/diffs, handoff and follow-up workflows, permissions, persistence, CSV escaping, validation, and overview grouping.
- `PortfolioRegressionTest` (8): revoked read permissions across details/aggregates/history/export, category-specific visibility, selective reset and audit retention, delegated acknowledgement, new-member slots, priority before truncation, inclusive date filtering, and terminal outreach rules.
- `CareRelayUiSmokeTest` (1): opens a real Stage, lays out all seven pages empty and populated at 1280×800 and 1024×680, traverses every page in all four roles, checks stale-detail removal, fires navigation and Reopen controls, checks Upcoming list behavior, and exercises keyboard card activation.

To capture rendered page images for manual review:

```powershell
.\mvnw.cmd "-Dcarerelay.ui.snapshots=target/ui-verification" test
```

Successful tests do not replace visual review. See [verification notes](docs/verification.md) for the checks performed and their limits.

## Documentation

- [Architecture](docs/architecture.md)
- [Data Model](docs/data-model.md)
- [Safety & Limitations](docs/safety-and-limitations.md)
- [Verification and portfolio walkthrough](docs/verification.md)
