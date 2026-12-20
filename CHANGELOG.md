# Changelog

Notable changes, newest first. Each release build is versioned `0.1.<build>`; entries below are
grouped by feature.

## 0.3 — Course library (#3)
- Courses tab: search your courses, add one by hand, edit or delete it.
- Per hole par and stroke index; tees with color, course rating, slope, optional 9-hole ratings and hole lengths.
- Plain-language validation (e.g. "Stroke indexes must use each number 1–18 once").

## 0.2 — Data model (#2)
- Local database for courses, tees, rounds, scores, shots, players and clubs (see `docs/DATA_MODEL.md`).

## 0.1 — Foundation (#1)
- Android app skeleton with bottom navigation (Play, Courses, History, Stats, Settings).
- Settings: distance units, light/dark theme.
- In-app updater: checks GitHub Releases daily (or on demand), verifies the download's SHA-256 and installs it.
- CI: tests and lint on every PR; signed releases on every merge to `main`.
