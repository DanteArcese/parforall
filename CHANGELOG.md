# Changelog

Notable changes, newest first. Each release build is versioned `0.1.<build>`; entries below are
grouped by feature.

## 0.7 — GPS rangefinder (#7)
- Each hole page shows live distances to the front, center and back of the green, measured along your line to the green.
- GPS accuracy indicator; yards or meters from Settings.
- Location is asked for only when you turn on GPS distances, and never leaves the phone. Scoring works without it.
- Optional: suggest the next hole when you've scored and walk onto the next tee (Settings → On the course, off by default).

## 0.6 — Courses from OpenStreetMap (#6)
- Courses → "Find a course on OpenStreetMap": search by name or find courses near you.
- Downloads holes, pars, stroke indexes, greens, tees, fairways, bunkers and water, and reports anything missing or estimated in plain words.
- "Update from OpenStreetMap" on a downloaded course shows what will change and keeps your own green positions, tees and ratings.

## 0.5 — Round history (#5)
- History tab lists every round, newest first, with date, holes and score.
- Round summary: edit scores (tap a hole on the scorecard or the pencil) and delete a round.
- Home shows your last round.

## 0.4 — Scorecard (#4)
- Start a round from Home or a course: pick tees and 18 holes, front 9 or back 9.
- One page per hole with big +/− buttons (first tap fills in par), putts, tee shot result, penalties and sand shots; green in regulation is worked out for you.
- Running score vs par, scorecard sheet, finish or discard the round. Scores are saved on every tap and the round can be resumed from Home.
- Round summary with scorecard, putts, fairways, greens and penalties.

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
