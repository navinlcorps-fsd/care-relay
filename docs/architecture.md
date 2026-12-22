# CareRelay Architecture

CareRelay is a single-process, offline Java 17 desktop application with strict separation between presentation, workflow rules, persistence, and utilities.

## Package Layout

- `com.carerelay`
  - `CareRelayApp`: JavaFX `Application` entry point (`1280x800` default, `1024x680` minimum).
  - `AppContainer`: Lightweight composition root wiring `DatabaseManager`, repositories, services, and `SessionContext`.
- `com.carerelay.model`
  - Immutable Java `record` types and status/role enums:
    - `Role`, `RecordType`, `HandoffStatus`, `FollowUpStatus`
    - `Person`, `CareCircleMember`, `CarePlanVersion`, `CarePlanAcknowledgement`
    - `MedicationHandoff`, `HandoffComment`, `FollowUpTask`, `FollowUpOutreach`
    - `PermissionRule`, `AuditEvent`, `OverviewMetrics`, `ActionItem`
- `com.carerelay.repository`
  - Parameterized JDBC repositories with safe try-with-resources handling.
  - `AuditRepository` is strictly append-only and read-only (`append`, `findAll`, `query`).
- `com.carerelay.service`
  - `SessionContext`: Local role simulation state with listener notifications.
  - `AuthorizationService`: Service-layer permission checks backed by `permission_rules` in SQLite.
  - `AuditService`: Append-only audit recording, read-only querying, CSV export; `updateEvent`/`deleteEvent` throw `UnsupportedOperationException`.
  - `PersonService`: Fictional person creation and reads, neutral context updates, care-circle membership.
  - `CarePlanService`: Transactional care-plan versioning, acknowledgement slot creation, diffing.
  - `MedicationHandoffService`: Verbatim handoff creation, strict status transition guards, comments.
  - `FollowUpService`: Follow-up creation, outreach logging, owner reassignment, transition guards, overdue checks.
  - `OverviewService`: Live computed counts and derived "Needs attention" items from persisted records.
  - `DemoDataService`: Opt-in fictional seed loader and Coordinator-only selective clearing; prior audit history is retained.
- `com.carerelay.ui`
  - Programmatic JavaFX UI with no FXML and no external CSS files.
  - `Theme`: Design tokens (deep plum rail, warm ivory canvas, sage/teal actions, coral attention states, serif headings, sans-serif body).
  - `UiComponents`: Reusable widgets (SVG shield-heart logo, avatars, pills, banners, dialogs, empty states).
  - `MainShell`: Left navigation rail, top role-simulation bar, persistent demo badge, page routing.
  - Seven page classes: `CareOverviewPage`, `PeopleCareCirclesPage`, `CarePlanWorkspacePage`, `MedicationHandoffsPage`, `FollowUpCoordinationPage`, `ActivityHistoryPage`, `SharingPermissionsPage`.
- `com.carerelay.util`
  - `DatabaseManager`: SQLite connection lifecycle, foreign keys, WAL mode, `ThreadLocal`-backed transaction coordinator.
  - `DateTimeUtil`, `TextDiffUtil`, `CsvExporter`, `ValidationException`, `PermissionDeniedException`.

## Transaction & Security Boundaries

- Multi-record mutations (e.g., inserting a new care-plan version, generating acknowledgement slots for care-circle members, and appending the audit event) run inside `DatabaseManager.inTransaction(...)`.
- Authorization is enforced inside service methods (`auth.require(...)`), never solely by hiding or disabling UI buttons.
- Audit events cannot be edited or deleted through `AuditService` or the UI.
- All SQL queries use `PreparedStatement` parameters.

## Read visibility and local role simulation

`AuthorizationService.canView` combines profile visibility with category visibility. Service lists filter inaccessible rows, detail readers require access, and mutations require visibility plus their action permission. Overview aggregates and audit/export readers use the same visibility rules. `MainShell` replaces stale page details with an access message if a detail is denied. Repositories are internal persistence components, not a public authenticated API.

`AuditService` is wired to authorization after the composition root creates both services, avoiding a construction cycle. Archived events remain in SQLite when a fictional profile is cleared; only the Coordinator can read events for removed profiles.

Care-plan acknowledgements are a role simulation. Receipt by a matching role is allowed; Coordinator delegation is explicit in the UI and always requires a note. Adding a circle member transactionally creates a pending slot for the current plan, leaving previous versions unchanged.

The priority queue sorts high-priority coordination work before applying its display limit. Acknowledged handoffs remain actionable until shared with home.
