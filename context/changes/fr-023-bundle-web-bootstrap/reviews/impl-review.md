<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-023 Bundle Web and Bootstrap Templates

- **Plan**: context/changes/fr-023-bundle-web-bootstrap/plan.md
- **Reviewed phases**: 1
- **Commits**: 0f52310 (p1)
- **Date**: 2026-12-27
- **Verdict**: APPROVED
- **Findings**: 0 critical, 0 warnings, 1 observation (accepted)

## Plan adherence

- Web template sources in `atlas-templates/webowa` (no node_modules) ✓
- pom: `bootstrap.version`/`templates.dir` properties; exec `npm install bootstrap@5.3.9 --prefix target/bootstrap-npm` (generate-resources) and `npm ci` in the built web template (process-resources); resources `addDefaultExcludes=false` + copy of Bootstrap `dist` to `bootstrap/bootstrap-5.3.9-dist`; antrun index at process-classes; committed index removed ✓
- Generated index: 518 files (438 in node_modules, 44 Bootstrap, no `.DS_Store`, no root `.gitignore`/`index.txt`) ✓
- `UNITS` + Javadoc; tests extended; 297 pass; deliberate break (web unit dropped) turned 3 tests red ✓
- `npm run build` passes on a copy of the built web template ✓
- Bootstrap stays a standalone library: installed to `<templates>\bootstrap`, copied to the desktop by the existing `BootstrapStep` ✓

## Observations

- O1 (accepted): every Maven build runs `npm ci` (~1 s with cache) and needs npm on PATH; documented in README.
