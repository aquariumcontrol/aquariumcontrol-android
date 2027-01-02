=========================
Android Release Procedure
=========================

Release preparation for ``aquariumcontrol-android`` is automated via
``scripts/prepare_release.sh``. For full script options and technical details,
see the repository documentation:

* `RELEASE.md <https://github.com/aquariumcontrol/aquariumcontrol-android/blob/main/RELEASE.md>`_
* `scripts/prepare_release.sh <https://github.com/aquariumcontrol/aquariumcontrol-android/blob/main/scripts/prepare_release.sh>`_

Prerequisites
=============

#. Ensure your working tree in ``aquariumcontrol-android`` is clean and checked
   out on ``main``: ``git checkout main && git pull``.
#. Ensure JDK 21 and the Android SDK are configured (matching
   ``local.properties``).
#. Ensure sibling repositories ``../aquariumcontrol-doc`` and
   ``../aquariumcontrol-api`` are present so test results can be recorded and
   the static API contract check can run.
#. Configure your Google Play upload keystore in a local, gitignored
   ``keystore.properties`` file (see below).

One-Time Release Signing Setup
==============================

To build a **signed** ``app-release.aab`` directly from Gradle and
``scripts/prepare_release.sh`` (without Android Studio's signing wizard),
create a local ``keystore.properties`` file in the root of
``aquariumcontrol-android``:

.. code-block:: properties

   storeFile=/absolute/path/to/your-upload-key.jks
   keyAlias=your-key-alias
   # Optional: omit passwords to be prompted securely at release time, or set
   # them here (with `chmod 600 keystore.properties`) for unattended builds:
   # storePassword=...
   # keyPassword=...

Alternatively, pass ``ANDROID_KEYSTORE_PATH``, ``ANDROID_KEY_ALIAS``,
``ANDROID_STORE_PASSWORD``, and ``ANDROID_KEY_PASSWORD`` as environment
variables. ``keystore.properties``, ``*.jks``, and ``*.keystore`` are listed
in ``.gitignore`` so signing credentials are never committed.

.. note::

   If ``keystore.properties`` is absent, plain ``./gradlew :app:assembleRelease``
   still compiles unsigned for local development, whereas
   ``scripts/prepare_release.sh`` fails fast unless ``--unsigned`` is passed
   explicitly.

Updating Version Information (Info Screen & App Bundle)
=======================================================

``app/build.gradle.kts`` is the **single source of truth** for the Android
application version:

* ``versionName`` — marketing version shown to users (e.g. ``3.5.0``)
* ``versionCode`` — monotonically increasing Play Store integer build code

Gradle generates ``BuildConfig.VERSION_NAME`` and ``BuildConfig.VERSION_CODE``
in the ``:app`` module (``buildFeatures { buildConfig = true }``), and
``MainActivity`` passes ``Version: <versionName> (Build <versionCode>)`` into
``InfoScreen`` / ``InfoHeaderComposable``. You do **not** need to update
``strings.xml`` or any Kotlin UI file manually when bumping the version.

You can update the version in either of two ways:

* **Automated (recommended):** Run ``./scripts/prepare_release.sh --version <ver>``
  (optionally with ``--version-code <num>``). The script updates both
  ``versionName`` and ``versionCode`` in ``app/build.gradle.kts`` (defaulting
  ``versionCode`` to ``current + 1``).
* **Manual:** Edit ``versionCode`` and ``versionName`` in
  ``app/build.gradle.kts``.

Prepare, Test, Record, and Build the Release Bundle
===================================================

From the ``aquariumcontrol-android`` directory, run the release preparation
script with the target version (for example, ``3.5.0``). Using a dedicated
release branch is **optional**:

* **Without a release branch (directly on main):**

  .. code-block:: bash

     ./scripts/prepare_release.sh --version 3.5.0 --no-branch

* **With an optional release branch (release/YYYYMMDD_NN):**

  .. code-block:: bash

     ./scripts/prepare_release.sh --version 3.5.0

  You can also specify a custom branch name with ``--branch <name>``.

To preview all planned steps without modifying files or running builds, run
with ``--dry-run`` first:

.. code-block:: bash

   ./scripts/prepare_release.sh --version 3.5.0 --no-branch --dry-run

The script automatically performs the following steps:

#. Verifies clean git status on ``main`` and locates sibling
   ``aquariumcontrol-doc`` and ``aquariumcontrol-api`` repositories.
#. Updates ``versionName`` and ``versionCode`` in ``app/build.gradle.kts``.
#. Executes all JUnit unit tests (``./gradlew testDebugUnitTest``) and Compose
   Preview screenshot tests (``./gradlew validateDebugScreenshotTest``), plus
   ``./gradlew lint`` when ``--with-lint`` is passed.
#. Runs the static Mobile-to-API contract check
   (``check_android_api_contract.py``).
#. Records version-linked JUnit test results into ``docs/test_results/``
   (``latest.json`` and ``v<version>.json``) via
   ``aquariumcontrol-doc/scripts/record_test_results.py``.
#. Builds the signed, R8 minified release Android App Bundle
   (``./gradlew :app:bundleRelease``) at
   ``app/build/outputs/bundle/release/app-release.aab`` and verifies its
   signature with ``jarsigner -verify``.
#. Commits the version bump and recorded ``docs/test_results/`` files on
   ``main`` and *(unless ``--no-branch`` is passed)* creates and checks out
   ``release/YYYYMMDD_NN``.

See `RELEASE.md <https://github.com/aquariumcontrol/aquariumcontrol-android/blob/main/RELEASE.md>`_
for additional flags (``--version-code``, ``--branch``, ``--no-branch``,
``--with-lint``, ``--skip-screenshots``, ``--skip-bundle``, ``--unsigned``,
``--skip-doc-record``).

Distribute on Google Play Console
=================================

Upload the generated ``app/build/outputs/bundle/release/app-release.aab``
bundle in **Google Play Console** (Testing / Production track), verify the
release notes and pre-launch checks, and roll out the release.

Tag and Push the Release
========================

After verifying the bundle and upload, create an annotated git tag on the
release commit using the ``v<version>`` convention (for example, ``v3.5.0``):

.. code-block:: bash

   git tag -a v3.5.0 -m "Release v3.5.0"
   git show --stat v3.5.0

Then push ``main`` and the release tag to GitHub:

.. code-block:: bash

   git push origin main
   git push origin v3.5.0

If you created an optional release branch, push it as well:

.. code-block:: bash

   git push -u origin release/YYYYMMDD_NN
