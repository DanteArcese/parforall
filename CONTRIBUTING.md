# Contributing

## Setup
1. Install Android Studio (or the Android SDK command-line tools) and JDK 21.
2. Clone the repo; Android Studio creates `local.properties` with `sdk.dir`.
3. Build: `./gradlew assembleDebug`. The debug app installs as "Par For All" next to a
   release install (it uses the `app.parforall.debug` id).

## Tests
```bash
./gradlew testDebugUnitTest lintDebug
```
Unit tests run on the JVM; database and UI tests use Robolectric (no emulator needed).

## Code style
- Kotlin official style. Small files, one feature per package under `feature/`.
- Pure logic (scoring, geometry, handicap, stats, games) lives in `domain/` with no Android imports and has unit tests.
- No logging of locations, names or scores in release builds.

## Database / schema rules
- Room schemas are exported to `app/schemas/`; commit them.
- Every schema change bumps the DB version and ships a migration plus a migration test.
- Record the change in `docs/DATA_MODEL.md`. Bump the backup format version if the backup changes.

## Pull requests
- Branch from `main`: `feature/<issue>-short-name` or `fix/short-name`.
- PR body starts with `Closes #<issue>` and follows the template.
- CI must be green before merging. Merges to `main` publish a signed release.

## Release signing (owner, one time)
CI signs releases with a key stored in repository secrets. Create it once on your own computer
(keep the `.jks` file and passwords somewhere safe — losing them means users must uninstall to update):

```bash
keytool -genkeypair -v -keystore parforall-release.jks -alias parforall \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 parforall-release.jks > keystore.b64     # macOS: base64 -i parforall-release.jks -o keystore.b64
```

Then in GitHub: **Settings → Secrets and variables → Actions → New repository secret**:

| Secret | Value |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | contents of `keystore.b64` |
| `SIGNING_STORE_PASSWORD` | the keystore password |
| `SIGNING_KEY_ALIAS` | `parforall` |
| `SIGNING_KEY_PASSWORD` | the key password |

Delete `keystore.b64` afterwards. Never commit the keystore.

To build a signed release locally, add `SIGNING_KEYSTORE_PATH`, `SIGNING_STORE_PASSWORD`,
`SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD` to `local.properties` (ignored by git).
