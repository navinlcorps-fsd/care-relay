# CareRelay verification and portfolio review

Verified locally on Windows on 22 December 2026. All screenshots contain fictional demo records. The existing default user database was not used for tests or the desktop walkthrough.

## Commands and outcomes

Baseline audit:

```powershell
& 'D:\Tools\Java\apache-maven-3.10.0\bin\mvn.cmd' -B -ntp test
```

Result before changes: 11 tests passed. The original test suite did not exercise the permission and workflow regressions found during source review.

Maven wrapper generation:

```powershell
& 'D:\Tools\Java\apache-maven-3.10.0\bin\mvn.cmd' -B -ntp org.apache.maven.plugins:maven-wrapper-plugin:3.3.2:wrapper '-Dmaven=3.9.9'
```

Result: BUILD SUCCESS. The repository now includes Windows and Unix wrapper scripts and Maven 3.9.9 configuration.

Final verification on JDK 17:

```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot'
.\mvnw.cmd -B -ntp "-Dcarerelay.ui.snapshots=target/ui-verification" verify
```

Result: **19 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**, in 32.355 seconds on the final run. Maven also creates `target/care-relay-1.0.0.jar`, a normal project JAR rather than a bundled executable. JavaFX emits an unnamed-module configuration warning during classpath-based JUnit startup; it does not prevent the tests or application from running. The SLF4J binding mismatch found in the baseline run has been fixed.

For routine use:

```powershell
.\mvnw.cmd clean verify
.\mvnw.cmd javafx:run
```

The first wrapper/build invocation requires internet for build dependencies. The application itself operates locally.

## Rendered UI review

The revised UI smoke test opens a real JavaFX Stage, waits for resize/layout pulses, and renders all seven pages in both an empty workspace and an explicitly loaded demo workspace at outer window sizes 1280×800 and 1024×680. It can save 28 PNGs under `target/ui-verification`. Client-area images are smaller than outer window dimensions because of window borders. These images were inspected for wrapping, readable controls, scrolling, and active navigation. Earlier screenshots exposed truncated headings, status badges, role controls, and narrow detail columns; these were corrected.

The live desktop application was also launched with an isolated database:

```powershell
$env:JAVA_TOOL_OPTIONS='-Dcarerelay.data.dir=D:/care-relay/target/manual-preview'
.\mvnw.cmd -B -ntp javafx:run
```

`JAVA_TOOL_OPTIONS` was set only in the launch command's process environment, not as a permanent Windows setting. The default workspace remains `%USERPROFILE%\.carerelay\carerelay.db`.

The desktop walkthrough covered:

- Empty overview and explicit fictional demo loading.
- All seven navigation pages: Overview, People & Circles, Care Plans, Medication Handoffs, Follow-ups, Activity History, Sharing & Permissions.
- Adding `Portfolio Test Caregiver (Fictional)` through the real member dialog.
- Verifying the new member immediately receives a pending acknowledgement on the existing latest plan.
- Recording a delegated acknowledgement with an explicit fictional receipt note; the member and recording actor are visible in both plan detail and audit history.
- Task Board / Upcoming List navigation, handoff gates, plan version comparison and scrollable detail panels.
- Closing the isolated instance, relaunching using Java 17, and confirming the member and acknowledgement audit event persisted.
- Exporting 8 fictional audit entries through the native save dialog, then checking the generated CSV header and actor/receipt content. The desktop automation's native filename control did not commit its requested destination, so the resulting synthetic CSV was moved into `target/manual-preview/verified-audit-export.csv` after verification.

## Automated regression coverage

The original ten core tests remain, plus eight focused regressions covering:

1. Revoked reads across lists, details, aggregate counts, audit history, and exports, including export of stale selections.
2. Category-specific visibility while other permitted categories remain accessible.
3. Coordinator-only selective demo clearing, preservation of non-demo profiles, retained audit history, and persistence on reopen.
4. Matching-role acknowledgement and explicit Coordinator delegation with a required note.
5. New-member current-plan slots without rewriting historical acknowledgement snapshots.
6. Priority ordering before display truncation and acknowledged handoffs remaining actionable until shared.
7. Inclusive date filtering through fractional seconds and reversed-date validation.
8. Outreach rejection for terminal tasks and successful outreach after reopening a cancelled task.

The real-Stage UI test also traverses every page under every demo role, checks stale profile removal, fires navigation and Reopen buttons, checks that Upcoming List excludes completed work, and exercises Enter activation of a focusable card. Workflow services, not UI visibility alone, enforce permissions.

## Selected screenshots

![Overview with fictional records](screenshots/overview.png)

![Versioned care plan workspace](screenshots/care-plan.png)

![Follow-up task board](screenshots/follow-ups.png)

## Limits of verification

- Remote GitHub Actions was not executed. The Ubuntu workflow now uses `xvfb-run` for JavaFX tests; local verification was on Windows.
- macOS, large datasets, accessibility screen readers, and production integrations were not tested.
- Selective clearing and denied-permission cases were tested against isolated databases, not by deleting the user's existing data through the desktop UI.
- This is a local fictional-data portfolio application. Simulated roles are not authenticated identities, and the SQLite file is not a security boundary.
- The UI performs local database work on the JavaFX thread and is intended for small demonstration workspaces.

## Interview walkthrough

Show opt-in demo loading, create or compare a plan version, add a circle member, record an explicit receipt, coordinate a follow-up through confirmation/completion or cancellation/reopening, then inspect the append-only history and CSV. Explain the transaction boundaries, per-person permission rules, SQLite persistence, and deliberate distinction between role simulation and real authentication.
