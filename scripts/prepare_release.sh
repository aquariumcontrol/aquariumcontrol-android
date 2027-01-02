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
KEYSTORE_PROPERTIES_FILE="$REPO_ROOT/keystore.properties"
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
ALLOW_UNSIGNED=0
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
  --unsigned                Allow building an unsigned release .aab (not uploadable to Play Console).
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
        --unsigned)
            ALLOW_UNSIGNED=1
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

read_keystore_prop() {
    local key="$1"
    [[ -f "$KEYSTORE_PROPERTIES_FILE" ]] || return 0
    python3 - "$KEYSTORE_PROPERTIES_FILE" "$key" <<'PY'
import sys

path, target = sys.argv[1:3]
with open(path, "r", encoding="utf-8") as f:
    for raw in f:
        line = raw.strip()
        if not line or line.startswith("#") or line.startswith("!"):
            continue
        if "=" in line:
            k, v = line.split("=", 1)
        elif ":" in line:
            k, v = line.split(":", 1)
        else:
            continue
        if k.strip() == target:
            print(v.strip())
            break
PY
}

find_jarsigner() {
    if command -v jarsigner >/dev/null 2>&1; then
        command -v jarsigner
        return 0
    fi
    if [[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/jarsigner" ]]; then
        printf "%s\n" "$JAVA_HOME/bin/jarsigner"
        return 0
    fi
    local studio_jbr="/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/jarsigner"
    if [[ -x "$studio_jbr" ]]; then
        printf "%s\n" "$studio_jbr"
        return 0
    fi
    return 1
}

verify_aab_signature() {
    local aab="$1"
    # First confirm a signature block actually exists (jarsigner -verify exits 0 on unsigned jars!)
    python3 - "$aab" <<'PY' || die "Release AAB $aab is UNSIGNED (no META-INF/*.RSA|*.EC|*.DSA signature block found)."
import sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as z:
    sigs = [n for n in z.namelist() if n.startswith("META-INF/") and n.upper().endswith((".RSA", ".EC", ".DSA"))]
    if not sigs:
        sys.exit(1)
    print(f"    Found AAB signature block: {', '.join(sigs)}")
PY

    local js
    if js="$(find_jarsigner)"; then
        if "$js" -verify "$aab" >/dev/null 2>&1; then
            info "Cryptographically verified release AAB signature via jarsigner."
            return 0
        else
            die "Signature verification failed for $aab (jarsigner -verify returned non-zero)."
        fi
    fi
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

# --- Resolve release signing configuration ---
SIGNING_STATUS="skipped (--skip-bundle)"
EFFECTIVE_STORE_FILE=""
EFFECTIVE_KEY_ALIAS=""
EFFECTIVE_STORE_PASSWORD=""
EFFECTIVE_KEY_PASSWORD=""

if [[ "$SKIP_BUNDLE" -eq 0 ]]; then
    if [[ "$ALLOW_UNSIGNED" -eq 1 ]]; then
        SIGNING_STATUS="unsigned (--unsigned)"
    else
        RAW_STORE_FILE="${ANDROID_KEYSTORE_PATH:-$(read_keystore_prop storeFile)}"
        EFFECTIVE_KEY_ALIAS="${ANDROID_KEY_ALIAS:-$(read_keystore_prop keyAlias)}"
        EFFECTIVE_STORE_PASSWORD="${ANDROID_STORE_PASSWORD:-$(read_keystore_prop storePassword)}"
        EFFECTIVE_KEY_PASSWORD="${ANDROID_KEY_PASSWORD:-$(read_keystore_prop keyPassword)}"

        if [[ -z "$RAW_STORE_FILE" || -z "$EFFECTIVE_KEY_ALIAS" ]]; then
            cat >&2 <<EOF
❌ Error: Release signing is not configured (missing storeFile and/or keyAlias).

Create a gitignored '$KEYSTORE_PROPERTIES_FILE' file with:
  storeFile=/absolute/path/to/your-upload-key.jks
  keyAlias=your-key-alias
  # Optional (if omitted, prepare_release.sh prompts securely at runtime):
  # storePassword=...
  # keyPassword=...

Or set ANDROID_KEYSTORE_PATH and ANDROID_KEY_ALIAS environment variables.
To intentionally build an unsigned bundle, pass --unsigned.
EOF
            exit 1
        fi

        if [[ "$RAW_STORE_FILE" == "~/"* ]]; then
            EFFECTIVE_STORE_FILE="$HOME/${RAW_STORE_FILE#\~/}"
        elif [[ "$RAW_STORE_FILE" == /* ]]; then
            EFFECTIVE_STORE_FILE="$RAW_STORE_FILE"
        else
            EFFECTIVE_STORE_FILE="$REPO_ROOT/$RAW_STORE_FILE"
        fi

        [[ -f "$EFFECTIVE_STORE_FILE" ]] \
            || die "Configured keystore file does not exist: $EFFECTIVE_STORE_FILE"

        if [[ -n "$EFFECTIVE_STORE_PASSWORD" ]]; then
            SIGNING_STATUS="signed (alias=$EFFECTIVE_KEY_ALIAS, keystore=$EFFECTIVE_STORE_FILE)"
        else
            SIGNING_STATUS="signed (alias=$EFFECTIVE_KEY_ALIAS, keystore=$EFFECTIVE_STORE_FILE; will prompt for password)"
        fi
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
info "Bundle signing:  $SIGNING_STATUS"

if [[ "$DRY_RUN" -eq 1 ]]; then
    log "Dry run complete — no changes were made."
    exit 0
fi

# Prompt securely for missing signing passwords upfront before modifying any files
if [[ "$SKIP_BUNDLE" -eq 0 && "$ALLOW_UNSIGNED" -eq 0 ]]; then
    if [[ -z "$EFFECTIVE_STORE_PASSWORD" ]]; then
        if [[ -t 0 ]]; then
            read -r -s -p "Keystore storePassword ($EFFECTIVE_KEY_ALIAS): " EFFECTIVE_STORE_PASSWORD
            printf "\n"
            [[ -n "$EFFECTIVE_STORE_PASSWORD" ]] || die "Keystore storePassword cannot be empty."
        else
            die "Keystore storePassword is not set and stdin is not interactive. Set ANDROID_STORE_PASSWORD or storePassword in keystore.properties."
        fi
    fi
    if [[ -z "$EFFECTIVE_KEY_PASSWORD" ]]; then
        if [[ -t 0 ]]; then
            read -r -s -p "Key password [Enter to reuse storePassword]: " EFFECTIVE_KEY_PASSWORD
            printf "\n"
            EFFECTIVE_KEY_PASSWORD="${EFFECTIVE_KEY_PASSWORD:-$EFFECTIVE_STORE_PASSWORD}"
        else
            EFFECTIVE_KEY_PASSWORD="$EFFECTIVE_STORE_PASSWORD"
        fi
    fi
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
        if [[ "$ALLOW_UNSIGNED" -eq 0 ]]; then
            ANDROID_KEYSTORE_PATH="$EFFECTIVE_STORE_FILE" \
            ANDROID_KEY_ALIAS="$EFFECTIVE_KEY_ALIAS" \
            ANDROID_STORE_PASSWORD="$EFFECTIVE_STORE_PASSWORD" \
            ANDROID_KEY_PASSWORD="$EFFECTIVE_KEY_PASSWORD" \
                ./gradlew :app:bundleRelease
        else
            ./gradlew :app:bundleRelease
        fi
    )
    [[ -f "$AAB_PATH" ]] || die "Expected release AAB not found at $AAB_PATH"
    if [[ "$ALLOW_UNSIGNED" -eq 0 ]]; then
        verify_aab_signature "$AAB_PATH"
        info "Built signed release bundle: $AAB_PATH"
    else
        warn "Built UNSIGNED release bundle (--unsigned): $AAB_PATH"
    fi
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
