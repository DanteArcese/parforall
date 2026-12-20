# Changelog

Notable changes, newest first. Each release build is versioned `0.1.<build>`; entries below are
grouped by feature.

## 0.2 — Data model (#2)
- Local database for courses, tees, rounds, scores, shots, players and clubs (see `docs/DATA_MODEL.md`).

## 0.1 — Foundation (#1)
- Android app skeleton with bottom navigation (Play, Courses, History, Stats, Settings).
- Settings: distance units, light/dark theme.
- In-app updater: checks GitHub Releases daily (or on demand), verifies the download's SHA-256 and installs it.
- CI: tests and lint on every PR; signed releases on every merge to `main`.
