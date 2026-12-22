# Safety, Privacy, and Limitations

## Portfolio Demonstration Only

CareRelay is a fictional portfolio demonstration project. It is **not** a medical device, electronic health record (EHR), clinical decision support system, or production care platform.

## Fictional Data

- The opt-in demo loader inserts entirely fictional people, clinics, care-circle roles, care-plan text, follow-up tasks, and placeholder medication handoff labels (e.g., `Demo Item A (Fictional)`).
- Every screen displays a clear fictional/demo indicator.
- CSV exports include a header notice stating `DEMO DATA / FICTIONAL RECORDS ONLY` and neutralize spreadsheet formula prefixes (`=`, `+`, `-`, `@`).

## No Clinical Functionality

CareRelay does **not**:
- Provide medical advice, diagnoses, risk scoring, or treatment recommendations.
- Calculate, suggest, validate, or modify medication doses.
- Perform emergency triage or urgent clinical alerts.
- Contact clinics, patients, or caregivers, or book real appointments.

Medication handoffs preserve entered text verbatim and remind users to confirm unclear instructions directly with the clinician.

## Local-Only Behavior

- All data is stored in a local SQLite file (`~/.carerelay/carerelay.db` unless overridden via `-Dcarerelay.data.dir`).
- The application makes zero network connections and uses no external APIs, messaging gateways, or cloud services.

## Role Simulation Is Not Authentication

- The local role switcher (`Patient`, `Caregiver`, `Clinician`, `Care Coordinator`) demonstrates service-layer permission enforcement and audit attribution.
- It provides **no** real authentication, password verification, cryptography, session security, or OS-level access control.

## Known Limitations

- Single-user local desktop workspace; no real-time multi-device sync or external notifications.
- Permissions and role simulation are for demonstration workflows only.
- SQLite file is unencrypted at rest; do not enter real personal or protected health information.

## Data clearing and retained history

Only the simulated Care Coordinator can create profiles, load the demo, or clear fictional profiles. Clearing deletes profiles with `demo_data = 1` and their dependent records using SQLite foreign keys. Profiles marked non-demo are preserved. All prior audit entries are retained, and a workspace reset event is appended. This is a demonstration reset, not a privacy-erasure mechanism.

Permissions apply to profile/category reads as well as actions, including dashboard aggregates and CSV export. They are application workflow rules; anyone who can open the local SQLite file or change the simulated role is outside that boundary. A matching role does not prove the identity of a particular member. Coordinator acknowledgements recorded on behalf of members include a required receipt note and the recording actor.

## Packaging and operating limits

- Launch through the Maven wrapper and JavaFX plugin; there is no packaged native installer or standalone fat JAR.
- First build needs internet access to obtain build dependencies; the application itself has no external integrations.
- Seven pages are designed for laptop windows at least 1024×680. Long detail panels scroll vertically; the task board deliberately scrolls horizontally.
- Database operations run on the JavaFX thread. This is appropriate for small local demo workspaces; large datasets or storage stalls may pause the UI. No background sync or large-scale performance claim is made.
- Windows was exercised locally. Linux CI is configured with Xvfb but remote GitHub Actions was not run during local verification. macOS was not tested.
