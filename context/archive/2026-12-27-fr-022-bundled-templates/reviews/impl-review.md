<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-022 Bundled Templates

- **Plan**: context/changes/fr-022-bundled-templates/plan.md
- **Reviewed phases**: 1, 2
- **Commits**: 822aad4 (p1), 1206d57 (p2)
- **Date**: 2026-12-27
- **Verdict**: APPROVED
- **Findings**: 0 critical, 0 warnings, 1 observation (accepted)

## Plan adherence

| Plan item | Status |
|---|---|
| Resources under `atlas-templates/` (non-package directory), `index.txt` incl. the 4 jars, nested `.gitignore` | ✓ — `git ls-files` lists the `.iml`, `modules.xml`, `libraries/javafx.xml` files |
| `maven-dependency-plugin` copy at `generate-resources` | ✓ — jars present in `target/classes/atlas-templates/desktopowa/javafx/lib`; `javafx:run` forks `process-classes`, so it runs before start |
| `BundledTemplates.install`: root/subfolder/unit link refusal, teacher template skipped, `.atlas-nowy` copy-then-move, empty target replaced, per-unit errors | ✓ |
| `PathValidator.validateTemplatesLocation` (field + overlaps, no existence) | ✓ |
| `App.start` installs only on loaded settings with a valid templates location; stderr only | ✓ |
| PRD FR-022 | ✓ |

## Checks

- Tests: 294 pass, junction tests ran (not skipped); deliberate break (teacher guard removed) turned `teachersTemplateIsNeverTouched` and `secondRunInstallsNothing` red.
- Old flat `desktopowa` layout: its files stay, `javafx`/`swing` get installed next to them (test `oldFlatDesktopTemplateGetsTheToolkitFolders`).

## Observations

- O1 (accepted): a junction planted on an ancestor of the templates folder is not detected — the same residual risk the create/delete steps document; the templates path is still checked against the system-location rules first.
- The nested `.gitignore` is also copied to `target/classes` as a resource; it is not in the index, so it is never installed.
