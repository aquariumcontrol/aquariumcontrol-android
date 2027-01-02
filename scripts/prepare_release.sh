#!/usr/bin/env bash

# SPDX-License-Identifier: MIT
# Copyright (c) 2026 Uwe Martin
#
# Permission is hereby granted, free of charge, to any person obtaining a copy
# of this software and associated documentation files (the "Software"), to deal
# in the Software without restriction, including without limitation the rights
# to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
# copies of the Software, and to permit persons to whom the Software is
# furnished to do so, subject to the following conditions:
#
# The above copyright notice and this permission notice shall be included in all
# copies or substantial portions of the Software.
#
# THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
# IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
# FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
# AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
# LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
# OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
# SOFTWARE.

#
# Automate Android Google Play release preparation for AquariumControl:
#   1. Verify clean git state on `main` and locate sibling doc/api repos
#   2. Update versionName and versionCode in app/build.gradle.kts (single source
#      of truth for the app bundle and the in-app Info screen via BuildConfig)
#   3. Run all JUnit unit tests (`./gradlew testDebugUnitTest`)
#   4. Validate all Compose Preview screenshot tests (`./gradlew validateDebugScreenshotTest`)
#   5. Verify Mobile-to-API contract (`check_android_api_contract.py`)
#   6. Record version-linked test results into docs/test_results/ via
#      aquariumcontrol-doc/scripts/record_test_results.py (`--snapshot`)
#   7. Optionally run `./gradlew lint` (`--with-lint`) and build the release
#      Android App Bundle (`./gradlew :app:bundleRelease`)
#   8. Commit version bump + recorded test results on `main` and optionally
#      create/check out a release branch (`release/YYYYMMDD_NN` unless `--no-branch`)
#
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
WORKSPACE_ROOT="$(cd "$REPO_ROOT/.." && pwd)"

APP_GRADLE_FILE="$REPO_ROOT/app/build.gradle.kts"
MAIN_BRANCH="main"
DOC_DIR="$WORKSPACE_ROOT/aquariumcontrol-doc"
API_DIR="$WORKSPACE_ROOT/aquariumcontrol-api"

NEW_VERSION=""
NEW_VERSION_CODE=""
RELEASE_BRANCH=""
NO_BRANCH=0
WITH_LINT=0
SKIP_SCREENSHOTS=0
SKIP_BUNDLE=0
SKIP_DOC_RECORD=0
DRY_RUN=0

usage() {
    cat <<EOF
Usage: $(basename "$0") [options]

Automate Android release preparation for AquariumControl (version bump in
app/build.gradle.kts, unit + screenshot tests, API contract check, recording
test results into docs/test_results/, release AAB build, and optional release
branch creation).

Options:
  -v, --version <ver>       Marketing versionName (e.g. 3.5.0).
                            If omitted in an interactive terminal, you will be prompted.
  -c, --version-code <num>  Integer versionCode (default: current + 1).
  -n, --branch <name>       Release branch name (default: release/YYYYMMDD_NN).
  --no-branch               Skip creating a release branch and stay on main.
  --doc-dir <path>          Path to sibling aquariumcontrol-doc repo
                            (default: ../aquariumcontrol-doc).
  --api-dir <path>          Path to sibling aquariumcontrol-api repo
                            (default: ../aquariumcontrol-api).
  --with-lint               Also run ./gradlew lint before building.
  --skip-screenshots        Skip ./gradlew validateDebugScreenshotTest.
  --skip-bundle             Skip ./gradlew :app:bundleRelease.
  --skip-doc-record         Skip recording JUnit results into docs/test_results/.
  --dry-run                 Print planned steps without modifying files, git, or running builds.
  -h, --help                Show this help message

Examples:
  $(basename "$0") --version 3.5.0 --no-branch
  $(basename "$0") --version 3.5.0 --version-code 21
  $(basename "$0") --version 3.5.0 --no-branch --dry-run
EOF
}

log()  { printf "\n==> %s\n" "$*"; }
info() { printf "    %s\n" "$*"; }
warn() { printf "⚠️  %s\n" "$*" >&2; }
die()  { printf "❌ Error: %s\n" "$*" >&2; exit 1; }

while [[ $# -gt 0 ]]; do
    case "$1" in
        -v|--version)
            [[ $# -ge 2 ]] || die "Missing value for $1"
            NEW_VERSION="$2"
            shift 2
            ;;
        -c|--version-code)
            [[ $# -ge 2 ]] || die "Missing value for $1"
            NEW_VERSION_CODE="$2"
            shift 2
            ;;
        -n|--branch)
            [[ $# -ge 2 ]] || die "Missing value for $1"
            RELEASE_BRANCH="$2"
            shift 2
            ;;
        --no-branch)
            NO_BRANCH=1
            shift
            ;;
        --doc-dir)
            [[ $# -ge 2 ]] || die "Missing value for $1"
            DOC_DIR="$2"
            shift 2
            ;;
        --api-dir)
            [[ $# -ge 2 ]] || die "Missing value for $1"
            API_DIR="$2"
            shift 2
            ;;
        --with-lint)
            WITH_LINT=1
            shift
            ;;
        --skip-screenshots)
            SKIP_SCREENSHOTS=1
            shift
            ;;
        --skip-bundle)
            SKIP_BUNDLE=1
            shift
            ;;
        --skip-doc-record)
            SKIP_DOC_RECORD=1
            shift
            ;;
        --dry-run)
            DRY_RUN=1
            shift
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            die "Unknown option: $1 (use --help for usage)"
            ;;
    esac
done

gradle_versions() {
    local mode="$1" # "read" or "write"
    local ver="${2:-}"
    local code="${3:-}"
    python3 - "$APP_GRADLE_FILE" "$mode" "$ver" "$code" <<'PY'
import re
import sys

gradle_path, mode, new_ver, new_code = sys.argv[1:5]

with open(gradle_path, "r", encoding="utf-8") as f:
    text = f.read()

vc_m = re.search(r"(\bversionCode\s*=\s*)(\d+)", text)
vn_m = re.search(r'(\bversionName\s*=\s*")([^"]+)(")', text)
if not vc_m or not vn_m:
    sys.exit(f"Could not locate versionCode / versionName in {gradle_path}")

if mode == "read":
    print(f"{vn_m.group(2)} {vc_m.group(2)}")
elif mode == "write":
    updated = re.sub(r"(\bversionCode\s*=\s*)\d+", rf"\g<1>{new_code}", text, count=1)
    updated = re.sub(r'(\bversionName\s*=\s*")[^"]+(")', rf"\g<1>{new_ver}\g<2>", updated, count=1)
    with open(gradle_path, "w", encoding="utf-8") as f:
        f.write(updated)
    print(f"Updated app/build.gradle.kts to versionName=\"{new_ver}\", versionCode={new_code}")
else:
    sys.exit(f"Unknown mode: {mode}")
PY
}

next_release_branch() {
    local today
    today="$(date +%Y%m%d)"
    local seq=1
    while true; do
        local candidate
        candidate="$(printf "release/%s_%02d" "$today" "$seq")"
        if ! git -C "$REPO_ROOT" show-ref --verify --quiet "refs/heads/$candidate" \
           && ! git -C "$REPO_ROOT" show-ref --verify --quiet "refs/remotes/origin/$candidate"; then
            printf "%s\n" "$candidate"
            return 0
        fi
        seq=$((seq + 1))
    done
}

# --- Pre-flight checks ---
log "Running pre-flight checks"

for tool in git python3; do
    command -v "$tool" >/dev/null 2>&1 || die "'$tool' is not installed or not in PATH."
done
[[ -x "$REPO_ROOT/gradlew" ]] || die "Gradle wrapper not found at $REPO_ROOT/gradlew"
[[ -f "$APP_GRADLE_FILE" ]] || die "App build file not found at $APP_GRADLE_FILE"

CURRENT_BRANCH="$(git -C "$REPO_ROOT" rev-parse --abbrev-ref HEAD)"
[[ "$CURRENT_BRANCH" == "$MAIN_BRANCH" ]] || die "Must be on '$MAIN_BRANCH' branch (currently on '$CURRENT_BRANCH')."

if [[ -n "$(git -C "$REPO_ROOT" status --porcelain)" ]]; then
    die "Working tree in '$REPO_ROOT' is not clean. Commit or stash your changes first."
fi

if [[ "$SKIP_DOC_RECORD" -eq 0 ]]; then
    [[ -f "$DOC_DIR/scripts/record_test_results.py" ]] \
        || die "record_test_results.py not found at $DOC_DIR/scripts/record_test_results.py (pass --doc-dir or --skip-doc-record)."
    if [[ -x "$DOC_DIR/.venv/bin/python" ]]; then
        DOC_PYTHON="$DOC_DIR/.venv/bin/python"
    else
        DOC_PYTHON="$(command -v python3)"
    fi
fi

read -r CURRENT_VERSION CURRENT_VERSION_CODE <<<"$(gradle_versions read)"
info "Repository:      $REPO_ROOT"
info "Current branch:  $CURRENT_BRANCH ($(git -C "$REPO_ROOT" rev-parse --short HEAD))"
info "Current version: $CURRENT_VERSION (versionCode $CURRENT_VERSION_CODE)"

# --- Resolve versionName, versionCode, and optional release branch ---
INTERACTIVE_PROMPT=0
if [[ -z "$NEW_VERSION" ]]; then
    if [[ -t 0 ]]; then
        INTERACTIVE_PROMPT=1
        read -r -p "Marketing versionName (current: $CURRENT_VERSION): " NEW_VERSION
        NEW_VERSION="${NEW_VERSION:-$CURRENT_VERSION}"
    else
        die "No --version provided and stdin is not interactive. Use --version <ver>."
    fi
fi

if [[ -z "$NEW_VERSION_CODE" ]]; then
    DEFAULT_CODE="$((CURRENT_VERSION_CODE + 1))"
    if [[ "$INTERACTIVE_PROMPT" -eq 1 ]]; then
        read -r -p "Integer versionCode [default: $DEFAULT_CODE]: " NEW_VERSION_CODE
        NEW_VERSION_CODE="${NEW_VERSION_CODE:-$DEFAULT_CODE}"
    else
        NEW_VERSION_CODE="$DEFAULT_CODE"
    fi
fi

[[ "$NEW_VERSION" =~ ^[0-9]+(\.[0-9]+){1,2}$ ]] || die "Invalid versionName '$NEW_VERSION' (expected e.g. 3.5.0)"
[[ "$NEW_VERSION_CODE" =~ ^[0-9]+$ && "$NEW_VERSION_CODE" -ge 1 ]] || die "Invalid versionCode '$NEW_VERSION_CODE' (expected positive integer)"

if [[ "$NO_BRANCH" -eq 1 && -n "$RELEASE_BRANCH" ]]; then
    die "Cannot combine --no-branch and --branch."
fi

if [[ "$NO_BRANCH" -eq 0 ]]; then
    if [[ -z "$RELEASE_BRANCH" ]]; then
        RELEASE_BRANCH="$(next_release_branch)"
    fi
    if git -C "$REPO_ROOT" show-ref --verify --quiet "refs/heads/$RELEASE_BRANCH"; then
        die "Local branch '$RELEASE_BRANCH' already exists."
    fi
    if git -C "$REPO_ROOT" show-ref --verify --quiet "refs/remotes/origin/$RELEASE_BRANCH"; then
        die "Remote branch 'origin/$RELEASE_BRANCH' already exists."
    fi
fi

log "Release plan"
info "Version:         $CURRENT_VERSION ($CURRENT_VERSION_CODE) -> $NEW_VERSION ($NEW_VERSION_CODE)"
info "Commit on:       $MAIN_BRANCH"
if [[ "$NO_BRANCH" -eq 0 ]]; then
    info "Release branch:  $RELEASE_BRANCH"
else
    info "Release branch:  skipped (--no-branch; staying on $MAIN_BRANCH)"
fi
info "Unit tests:      ./gradlew testDebugUnitTest"
info "Screenshots:     $( [[ "$SKIP_SCREENSHOTS" -eq 0 ]] && echo "./gradlew validateDebugScreenshotTest" || echo "skipped (--skip-screenshots)" )"
info "Lint:            $( [[ "$WITH_LINT" -eq 1 ]] && echo "./gradlew lint" || echo "skipped (pass --with-lint to enable)" )"
info "Record results:  $( [[ "$SKIP_DOC_RECORD" -eq 0 ]] && echo "docs/test_results/latest.json + v${NEW_VERSION}.json" || echo "skipped (--skip-doc-record)" )"
info "Release bundle:  $( [[ "$SKIP_BUNDLE" -eq 0 ]] && echo "./gradlew :app:bundleRelease" || echo "skipped (--skip-bundle)" )"

if [[ "$DRY_RUN" -eq 1 ]]; then
    log "Dry run complete — no changes were made."
    exit 0
fi

# --- Step 1: Bump versionName & versionCode in app/build.gradle.kts ---
log "Step 1/6: Updating app/build.gradle.kts to $NEW_VERSION (versionCode $NEW_VERSION_CODE)"
gradle_versions write "$NEW_VERSION" "$NEW_VERSION_CODE"

read -r ACTUAL_VER ACTUAL_CODE <<<"$(gradle_versions read)"
[[ "$ACTUAL_VER" == "$NEW_VERSION" && "$ACTUAL_CODE" == "$NEW_VERSION_CODE" ]] \
    || die "Version update verification failed (got $ACTUAL_VER / $ACTUAL_CODE)."

# --- Step 2: Run unit tests, screenshot validation, and optional lint ---
log "Step 2/6: Running Gradle verification suite"
(
    cd "$REPO_ROOT"
    ./gradlew testDebugUnitTest
    if [[ "$SKIP_SCREENSHOTS" -eq 0 ]]; then
        ./gradlew validateDebugScreenshotTest
    fi
    if [[ "$WITH_LINT" -eq 1 ]]; then
        ./gradlew lint
    fi
)

# --- Step 3: Static Mobile-to-API contract check ---
if [[ -f "$DOC_DIR/scripts/check_android_api_contract.py" && -d "$API_DIR" ]]; then
    log "Step 3/6: Checking Android-to-API contract"
    "${DOC_PYTHON:-python3}" "$DOC_DIR/scripts/check_android_api_contract.py" \
        --android-dir "$REPO_ROOT" \
        --api-dir "$API_DIR"
else
    log "Step 3/6: Skipping Android-to-API contract check (sibling doc/api repo not found)"
fi

# --- Step 4: Record version-linked test results for Sphinx-Needs ---
if [[ "$SKIP_DOC_RECORD" -eq 0 ]]; then
    log "Step 4/6: Recording test results into docs/test_results/"
    RUNNER_DESC="./gradlew testDebugUnitTest"
    if [[ "$SKIP_SCREENSHOTS" -eq 0 ]]; then
        RUNNER_DESC="./gradlew testDebugUnitTest validateDebugScreenshotTest"
    fi
    "$DOC_PYTHON" "$DOC_DIR/scripts/record_test_results.py" \
        --repo android \
        --repo-dir "$REPO_ROOT" \
        --junit "$REPO_ROOT" \
        --runner "$RUNNER_DESC" \
        --snapshot
else
    log "Step 4/6: Skipping test result recording (--skip-doc-record)"
fi

# --- Step 5: Build Release Android App Bundle (.aab) ---
AAB_PATH="$REPO_ROOT/app/build/outputs/bundle/release/app-release.aab"
if [[ "$SKIP_BUNDLE" -eq 0 ]]; then
    log "Step 5/6: Building Release Android App Bundle (:app:bundleRelease)"
    (
        cd "$REPO_ROOT"
        ./gradlew :app:bundleRelease
    )
    [[ -f "$AAB_PATH" ]] || die "Expected release AAB not found at $AAB_PATH"
    info "Built release bundle: $AAB_PATH"
else
    log "Step 5/6: Skipping release bundle build (--skip-bundle)"
fi

# --- Step 6: Commit version bump & recorded test results (+ optional release branch) ---
log "Step 6/6: Committing release metadata on '$MAIN_BRANCH'"
git -C "$REPO_ROOT" add app/build.gradle.kts
if [[ -d "$REPO_ROOT/docs/test_results" ]]; then
    git -C "$REPO_ROOT" add docs/test_results
fi

if [[ -n "$(git -C "$REPO_ROOT" diff --cached --name-only)" ]]; then
    git -C "$REPO_ROOT" commit -m "Prepare Android release $NEW_VERSION (versionCode $NEW_VERSION_CODE)"
else
    info "No staged metadata changes to commit on '$MAIN_BRANCH'."
fi

if [[ "$NO_BRANCH" -eq 0 ]]; then
    log "Creating and checking out optional release branch '$RELEASE_BRANCH'"
    git -C "$REPO_ROOT" checkout -b "$RELEASE_BRANCH"
else
    info "Staying on '$MAIN_BRANCH' (--no-branch)."
fi

log "Android release preparation complete!"
cat <<EOF
Next steps:
  1. Upload the signed release bundle to Google Play Console:
       $AAB_PATH
  2. Tag the release commit and push when ready:
       git tag -a v$NEW_VERSION -m "Release v$NEW_VERSION"
       git push origin $MAIN_BRANCH
       git push origin v$NEW_VERSION
EOF
if [[ "$NO_BRANCH" -eq 0 ]]; then
    printf "       git push -u origin %s\n" "$RELEASE_BRANCH"
fi
