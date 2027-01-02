================================
Android & KMP Verification Suite
================================

Component Test Plan for :need:`MOD__android` (``aquariumcontrol-android``,
including the cross-platform ``:shared`` KMP module consumed by both Android
and iOS). For the system-wide verification strategy, see
:doc:`/system/test_plan`.

Scope & Test Levels
===================

``aquariumcontrol-android`` combines five verification layers across the
Android Jetpack Compose modules and the shared KMP data/domain layer:

#. **Static Analysis (Linting)** — ``./gradlew lint`` across all Gradle modules.
#. **JUnit Unit Tests (auto-extracted below)** — 26 test suites (141 ``@Test``
   cases) covering all ``:shared`` repositories and Android ViewModels.
#. **Static Mobile-to-API Contract Check** — ``make check-android-api`` in
   ``aquariumcontrol-doc`` verifying every endpoint in ``:shared``'s
   ``WebApiUrls.kt`` against ``aquariumcontrol-api/api.php``.
#. **Compose Preview Screenshot Tests** — 66 screenshot test files validating
   portrait/landscape and light/dark renderings across modules without an
   emulator.
#. **Instrumented Emulator Tests** — 26 connected Android test suites verifying
   full-screen rendering and navigation callbacks on a Pixel 5 emulator.

Test Methodologies & Tools
==========================

* **Repository & ViewModel Unit Mocking:** JUnit unit tests mock Ktor
  ``*ApiService`` interfaces for ``:shared`` repositories and use ``MockK`` +
  ``Turbine`` to assert ``StateFlow`` emissions and UI event handling in
  Android ViewModels. Coverage is measured with **JaCoCo** (excluding generated
  DI code).
* **Static API Contract Verification (CI-Enforced):** Zero-dependency Python
  script ``scripts/check_android_api_contract.py`` confirms every declared
  endpoint in ``WebApiUrls.kt`` exists in ``aquariumcontrol-api/api.php``.
* **Multi-Configuration Visual Regression:** Compose Preview Screenshot Testing
  validates four variants (portrait/landscape × light/dark) quickly on the JVM;
  instrumented tests add full-screen screenshot verification
  (``<ScreenName>Test``) and interactive navigation callback assertions
  (``<ScreenName>UITest``) on an Android emulator.
* **Traceability & JUnit XML Ingestion:** Unit test suites carry
  ``// [utest->SW_REQ__android__*]`` annotations extracted into
  :doc:`generated_traces`; Gradle ``TEST-*.xml`` reports can be ingested by
  ``aquariumcontrol-doc``.

Test Environment & Execution
============================

Linting
-------

Run ``./gradlew lint`` (should yield zero warnings); use Android Studio code
inspection for deeper IDE-only static checks.

Unit Tests & JaCoCo Coverage
----------------------------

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
-----------------------------------

.. code-block:: bash

   cd aquariumcontrol-doc
   make check-android-api

Compose Preview Screenshot Tests
--------------------------------

* **Tests:** ``<module>/src/screenshotTest/kotlin/com/aquariumcontrol/<module>/``
* **Reference images:** ``<module>/src/screenshotTestDebug/kotlin/com/aquariumcontrol/<module>/``
* **HTML reports (reference, actual, delta):** ``build/reports/screenshotTest/preview/debug/``

.. code-block:: bash

   ./gradlew :<module>:updateDebugScreenshotTest     # Regenerate reference images
   ./gradlew :<module>:validateDebugScreenshotTest   # Validate against references

Omitting ``:<module>`` runs across all modules.

Instrumented Emulator Tests
---------------------------

.. important::

   Prior to executing the instrumented tests, the Android emulator must be
   started up manually (via Android Studio's **Device Manager** or the Android
   SDK ``emulator`` CLI) and verified with ``adb devices``. Gradle does not
   start an emulator automatically and will fail with
   ``DeviceException: No connected devices!`` if no running emulator or
   connected device is detected.

As of January 2027, the project utilizes the **Pixel 5** emulator (**API S**)
for instrumented snapshot testing.

.. code-block:: bash

   # 1. Start the Pixel 5 emulator manually (or launch it from Android Studio)
   ~/Library/Android/sdk/emulator/emulator -list-avds
   ~/Library/Android/sdk/emulator/emulator -avd <PIXEL_5_AVD_NAME> &
   ~/Library/Android/sdk/platform-tools/adb devices

   # 2. Run instrumented tests (single module or all modules)
   ./gradlew :<module>:connectedDebugAndroidTest
   ./gradlew connectedDebugAndroidTest

Reports are written to ``build/reports/androidTests/connected/debug/``. Each
instrumented screenshot test class provides a ``recordMode`` flag: ``true``
captures new images on the device under
``/data/data/com.laimburggasse.aquariumcontrol.<module>.test/files/screenshots_output/``
for download into the repository, while ``false`` validates against existing
references.

Quality Gates & Known Limitations
=================================

* **CI gate:** ``make check-android-api`` runs automatically in
  ``aquariumcontrol-doc`` GitHub Actions CI.
* **Release gate:** Before building a signed Play Store ``.aab``
  (:doc:`developer_guide`), ``./gradlew lint`` (zero warnings),
  ``testDebugUnitTest``, ``validateDebugScreenshotTest``, and
  ``connectedDebugAndroidTest`` must pass.
* **Known limitations:**

  * Two preview screenshot tests inside ``:feed``
    (``FeedProfileScheduleScreenTest``, ``FeedHistoryScreenTest``) run in
    landscape mode only due to JVM heap usage.
  * The ``:info`` screen is excluded from both preview screenshot tests and
    instrumented tests because ``LibrariesContainer`` renders dynamic content
    that cannot be mocked deterministically.

Traceable Test Cases
====================

.. needtable::
   :filter: type == 'test_case' and repo == 'aquariumcontrol-android'
   :columns: id; title; file; result; fully_verifies
   :style: table
