# CareRelay Data Model

CareRelay stores all state locally in SQLite (`~/.carerelay/carerelay.db` by default) with `PRAGMA foreign_keys = ON` and `PRAGMA journal_mode = WAL`.

## Tables

| Table | Purpose | Key Relationships / Constraints |
| --- | --- | --- |
| `app_meta` | Local metadata (e.g. demo load timestamp) | `meta_key` PK |
| `people` | Fictional person profiles and neutral coordination context | `id` PK |
| `care_circle_members` | Members attached to a person's care circle | `person_id` → `people(id) ON DELETE CASCADE` |
| `care_plan_versions` | Preserved care-plan instruction snapshots | `UNIQUE(person_id, version_number)`, FK `person_id` |
| `care_plan_acknowledgements` | Per-member acknowledgement state per plan version | `UNIQUE(plan_version_id, member_id)`, FKs `plan_version_id`, `person_id` |
| `medication_handoffs` | Verbatim clinician-supplied medication handoff records | `person_id` → `people(id) ON DELETE CASCADE` |
| `handoff_comments` | Coordination notes linked to a medication handoff | `handoff_id` → `medication_handoffs(id) ON DELETE CASCADE` |
| `follow_ups` | Clinic-recommended follow-up coordination requests | `person_id` → `people(id) ON DELETE CASCADE` |
| `follow_up_outreach` | Timestamped outreach log entries for a follow-up | `follow_up_id` → `follow_ups(id) ON DELETE CASCADE` |
| `permission_rules` | Per-person, per-role, per-record-type permissions | `UNIQUE(person_id, role, record_type)`, FK `person_id` |
| `audit_events` | Append-only chronological coordination audit trail | Indexed by `(person_id, created_at)` and `created_at` |

## Indexes

- `idx_circle_person` on `care_circle_members(person_id)`
- `idx_plans_person` on `care_plan_versions(person_id, version_number DESC)`
- `idx_ack_plan` on `care_plan_acknowledgements(plan_version_id)`
- `idx_handoff_person` on `medication_handoffs(person_id, status)`
- `idx_followup_person` on `follow_ups(person_id, status, due_date)`
- `idx_audit_person_time` on `audit_events(person_id, created_at DESC)`
- `idx_audit_time` on `audit_events(created_at DESC)`

## Retention and membership semantics

A new active circle member receives an acknowledgement slot for the latest plan version, if one exists. Historical plan acknowledgement snapshots remain unchanged. Receipt notes and actor attribution are kept in the acknowledgement and audit event.

Fictional profile clearing deletes only `people.demo_data = 1` and lets foreign-key cascades remove dependent records. `audit_events` deliberately has no cascading person foreign key, so history survives. The Coordinator can inspect archived entries for removed profiles; other roles cannot. No schema replacement or database reset is performed at startup.
