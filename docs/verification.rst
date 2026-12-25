================================
Android & KMP Verification Suite
================================

``aquariumcontrol-android`` combines four verification layers (see
:doc:`/development/android_application` for full Gradle commands):

1. **JUnit Unit Tests (auto-extracted below)** — 26 test suites (141 ``@Test``
   cases) covering all ``:shared`` repositories and Android ViewModels using
   MockK and Turbine, annotated with ``// [utest->SW_REQ__android__*]`` and
   automatically extracted into :doc:`generated_traces`.
2. **Static Mobile-to-API Contract Check** — ``make check-android-api`` in
   ``aquariumcontrol-doc`` verifies every endpoint in ``:shared``'s
   ``WebApiUrls.kt`` against ``aquariumcontrol-api/api.php``.
3. **Compose Preview Screenshot Tests** — 66 screenshot test files validating
   portrait/landscape and light/dark renderings across modules
   (``./gradlew validateDebugScreenshotTest``).
4. **Instrumented Emulator Tests** — 26 connected Android test suites verifying
   full-screen rendering and navigation callbacks on a Pixel 5 emulator
   (``./gradlew connectedDebugAndroidTest``).

Running Unit Tests & Ingesting JUnit XML
========================================

.. code-block:: bash

   cd aquariumcontrol-android
   ./gradlew testDebugUnitTest

   # Optional: populate live passed/failed status in aquariumcontrol-doc
   cd ../aquariumcontrol-doc
   make strict ANDROID_JUNIT_DIR=../aquariumcontrol-android

Auto-Extracted Unit Test Suites
===============================

.. needtable::
   :filter: type == 'test_case' and repo == 'aquariumcontrol-android'
   :columns: id; title; file; result; fully_verifies
   :style: table
