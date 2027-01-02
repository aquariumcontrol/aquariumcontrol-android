# Android Google Play Release Process

Release preparation is automated via [`scripts/prepare_release.sh`](scripts/prepare_release.sh).

## Quick Start

Make sure you are on a clean `main` branch in `aquariumcontrol-android`, then run:

```bash
# Release directly from main (without creating a release branch)
./scripts/prepare_release.sh --version 3.5.0 --no-branch

# Or with an optional release branch (release/YYYYMMDD_NN)
./scripts/prepare_release.sh --version 3.5.0
```

Preview everything first without modifying files or running builds:

```bash
./scripts/prepare_release.sh --version 3.5.0 --no-branch --dry-run
```

## One-Time Signing Setup (`keystore.properties`)

To produce a **signed** `app-release.aab` without Android Studio, create a gitignored `keystore.properties` file in the root of `aquariumcontrol-android`:

```properties
storeFile=/absolute/path/to/your-upload-key.jks
keyAlias=your-key-alias
# Optional: omit passwords here to have prepare_release.sh prompt securely (hidden input),
# or set them here (chmod 600 keystore.properties) for fully unattended builds:
# storePassword=...
# keyPassword=...
```

You can also provide these values via environment variables (`ANDROID_KEYSTORE_PATH`, `ANDROID_KEY_ALIAS`, `ANDROID_STORE_PASSWORD`, `ANDROID_KEY_PASSWORD`). `keystore.properties`, `*.jks`, and `*.keystore` are gitignored and must never be committed.

## Version Information (Info Screen & App Bundle)

`app/build.gradle.kts` (`versionName` and `versionCode`) is the single source of truth. Gradle generates `BuildConfig.VERSION_NAME` and `BuildConfig.VERSION_CODE`, and `MainActivity` passes `Version: <versionName> (Build <versionCode>)` to `InfoScreen` / `InfoHeaderComposable`. No manual edit to `strings.xml` is required.

## What the Script Automates

1. **Pre-flight checks**: Verifies `main` is checked out with a clean working tree and locates sibling `aquariumcontrol-doc` and `aquariumcontrol-api`.
2. **Version bump**: Updates `versionName` and `versionCode` (defaults to `current + 1`) in `app/build.gradle.kts`.
3. **Verification**: Runs `./gradlew testDebugUnitTest`, `./gradlew validateDebugScreenshotTest`, optional `./gradlew lint` (`--with-lint`), and `check_android_api_contract.py`.
4. **Record test results**: Invokes `aquariumcontrol-doc/scripts/record_test_results.py --repo android --snapshot` to update `docs/test_results/latest.json` and `docs/test_results/v<version>.json`.
5. **Signed release bundle**: Builds a signed, R8-optimized `app/build/outputs/bundle/release/app-release.aab` via `./gradlew :app:bundleRelease` (prompting securely for keystore passwords if omitted from `keystore.properties`) and verifies the signature with `jarsigner -verify`.
6. **Git commit & optional release branch**: Commits the version bump and recorded test results on `main`, and creates/checks out `release/YYYYMMDD_NN` unless `--no-branch` is passed.

## Final Manual Steps (Distribution, Tagging & Pushing)

1. Upload `app/build/outputs/bundle/release/app-release.aab` to **Google Play Console**.
2. Create an annotated git tag on the release commit and push `main` and the tag:
   ```bash
   git tag -a v3.5.0 -m "Release v3.5.0"
   git push origin main
   git push origin v3.5.0
   ```
3. If you created an optional release branch, push it as well:
   ```bash
   git push -u origin release/YYYYMMDD_NN
   ```

## Useful Flags

| Flag | Description |
| --- | --- |
| `-v, --version <ver>` | Marketing `versionName` (e.g. `3.5.0`). Prompts interactively if omitted. |
| `-c, --version-code <num>` | Integer `versionCode`. Defaults to `current + 1`. |
| `-n, --branch <name>` | Override the auto-generated `release/YYYYMMDD_NN` branch name. |
| `--no-branch` | Skip creating a release branch and stay on `main`. |
| `--with-lint` | Also run `./gradlew lint`. |
| `--skip-screenshots` | Skip `./gradlew validateDebugScreenshotTest`. |
| `--skip-bundle` | Skip `./gradlew :app:bundleRelease`. |
| `--unsigned` | Allow building an unsigned release `.aab` (not uploadable to Google Play Console). |
| `--skip-doc-record` | Skip recording JUnit results into `docs/test_results/`. |
| `--dry-run` | Print planned actions without making any changes. |
