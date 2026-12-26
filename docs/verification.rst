================================
Android & KMP Verification Suite
================================

``aquariumcontrol-android`` combines five verification layers across the
Android UI modules and the cross-platform ``:shared`` KMP module:

1. **Linting** — ``./gradlew lint`` static analysis.
2. **JUnit Unit Tests (auto-extracted below)** — 26 test suites (141 ``@Test``
   cases) covering all ``:shared`` repositories (mocking Ktor ``*ApiService``
   interfaces) and Android ViewModels (using ``MockK`` and ``Turbine``),
   annotated with ``// [utest->SW_REQ__android__*]`` and automatically
   extracted into :doc:`generated_traces`.
3. **Static Mobile-to-API Contract Check** — ``make check-android-api`` in
   ``aquariumcontrol-doc`` verifies every endpoint in ``:shared``'s
   ``WebApiUrls.kt`` against ``aquariumcontrol-api/api.php``.
4. **Compose Preview Screenshot Tests** — 66 screenshot test files validating
   portrait/landscape and light/dark renderings across modules.
5. **Instrumented Emulator Tests** — 26 connected Android test suites verifying
   full-screen rendering and navigation callbacks on a Pixel 5 emulator.

Linting
=======

Run ``./gradlew lint`` — this command shall yield no warnings. Use Android
Studio code inspection for deeper static analysis (a few IDE-only inspections
cannot be resolved automatically).

Unit Tests & Coverage
=====================

.. code-block:: bash

   cd aquariumcontrol-android
   ./gradlew :<module>:testDebugUnitTest       # Run unit tests for one module
   ./gradlew testDebugUnitTest                 # Run all unit tests
   ./gradlew createDebugUnitTestCoverageReport # Generate coverage report
   ./gradlew jacocoTestReport                  # JaCoCo report (excluding injected code)

JaCoCo HTML reports are written to
``<module>/build/reports/jacoco/jacocoTestReport/html``.

To populate live passed/failed test status in ``aquariumcontrol-doc``:

.. code-block:: bash

   cd ../aquariumcontrol-doc
   make strict ANDROID_JUNIT_DIR=../aquariumcontrol-android

Mobile-to-API Static Contract Check
===================================

``aquariumcontrol-doc`` includes a zero-dependency static check
(``scripts/check_android_api_contract.py``) verifying that every endpoint
declared in ``:shared``'s ``WebApiUrls.kt`` exists as a registered ``case`` in
``aquariumcontrol-api/api.php``:

.. code-block:: bash

   cd aquariumcontrol-doc
   make check-android-api

This check also runs automatically during ``make html``, ``make strict``, and
GitHub Actions CI.

Compose Preview Screenshot Tests
================================

Compose preview screenshot tests run quickly without an emulator, covering four
variants: portrait/landscape and light/dark mode.

**Locations:**

* Tests: ``<module>/src/screenshotTest/kotlin/com/aquariumcontrol/<module>/``
* Reference images: ``<module>/src/screenshotTestDebug/kotlin/com/aquariumcontrol/<module>/``
* HTML reports (reference, actual, delta): ``build/reports/screenshotTest/preview/debug/``

.. code-block:: bash

   ./gradlew :<module>:updateDebugScreenshotTest     # Regenerate reference images
   ./gradlew :<module>:validateDebugScreenshotTest   # Validate against references

Omitting ``:<module>`` runs across all modules.

**Limitations:**

* Two tests inside ``:feed`` (``FeedProfileScheduleScreenTest``,
  ``FeedHistoryScreenTest``) run in landscape mode only due to heap memory
  usage.
* The ``:info`` screen is excluded because ``LibrariesContainer`` renders
  dynamic content that cannot be mocked.

Instrumented Emulator Tests
===========================

Instrumented tests run against an Android emulator (Pixel 5, API S) and cover
full-screen screenshot verification (``<ScreenName>Test``) and navigation
callback verification (``<ScreenName>UITest``). The ``:info`` screen is excluded
because ``LibrariesContainer`` cannot be mocked.

.. code-block:: bash

   ./gradlew :<module>:connectedDebugAndroidTest

Reports are written to ``build/reports/androidTests/connected/debug/``. Each
instrumented screenshot test class provides a ``recordMode`` flag: ``true``
captures new images on the device under
``/data/data/com.laimburggasse.aquariumcontrol.<module>.test/files/screenshots_output/``
for download into the repository, while ``false`` validates against existing
references.

Auto-Extracted Unit Test Suites
===============================

.. needtable::
   :filter: type == 'test_case' and repo == 'aquariumcontrol-android'
   :columns: id; title; file; result; fully_verifies
   :style: table
