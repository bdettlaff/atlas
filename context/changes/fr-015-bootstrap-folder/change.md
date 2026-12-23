---
change_id: fr-015-bootstrap-folder
title: Recreate the desktop bootstrap folder from the template (FR-015)
status: impl_reviewed
created: 2026-12-11
updated: 2026-12-23
archived_at: null
---

## Notes

first real preparation step: recreate the "bootstrap" folder on the desktop from the templates folder's bootstrap\ subfolder (PRD FR-015), as a StepHandler for StepKind.BOOTSTRAP_RECREATE using the validated StationPaths snapshot from FR-014; must be safe to re-run and never touch anything outside the target folder
