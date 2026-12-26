=========================
Android Developer Guide
=========================

Developer, architecture, build, and release guide for the Android mobile
application (``aquariumcontrol-android``).

The app is available on the
`Google Play Store <https://play.google.com/store/apps/details?id=com.laimburggasse.aquariumcontroller>`_.

For related component documentation, see:

* **Modules & Components:** :doc:`components` (:need:`MOD__android`)
* **Architecture View:** :doc:`architecture` (:need:`COMP_ARC__android__kmp_and_module_architecture`)
* **Shared KMP Module:** :doc:`shared_kmp`
* **Testing & Verification:** :doc:`verification`
* **Software Requirements:** :doc:`requirements/index`

Technology Stack
================

The app is written completely in Kotlin:

* **UI:** Jetpack Compose
* **Shared Data & Domain Layer:** Kotlin Multiplatform (:doc:`shared_kmp`)
* **Dependency Injection:** `kotlin-inject <https://github.com/evant/kotlin-inject>`_
* **Networking:** `Ktor <https://ktor.io>`_ for REST API communication (:need:`INT__rest_api`)
* **Persistence:** Room (KMP) for local profiles and cached history logs, DataStore for lightweight preferences
* **Pattern:** Clean Architecture with MVVM presentation

Module & Layer Organization
===========================

See :doc:`components` for the full inventory of Gradle modules (``:app``,
``:shared``, ``:common``, and the ten feature modules). The main ``:app`` module
holds ``AndroidManifest.xml``, the custom ``Application`` class initializing
the ``kotlin-inject`` graph, and the single ``MainActivity`` hosting the
Compose ``NavHost``. None of the library modules depend on ``:app``.

Shared KMP (``:shared``) vs. Android Common (``:common``)
---------------------------------------------------------

* **Shared KMP** (``:shared`` — Cross-platform Data & Domain): Holds ``DataFetchResult``
  (``Success``, ``Error``, ``Loading``, ``Empty``), ``WebApiParams``,
  ``WebApiUrls``, ``HistoryRemoteMediator``, Ktor ``*ApiService`` /
  ``Ktor*ApiService`` clients, Room database and DAOs, ``SessionManager`` /
  ``ControllerProfile``, ``SetValsSanityCheckResult`` (heating/ventilation
  sanity checks), ``GlobalConstants``, and shared ``kotlin-inject`` DI modules.
* **Android Common** (``:common`` — Android-only Presentation): Holds ``MainScaffold``, the main
  drop-down navigation menu (``MainDropDownMenu*``), ``GenericHistoryScreen``
  and ``HistoryViewModel``, Material theme composables, shared input/display
  composables (``HyperlinkTextComposable``,
  ``NumericDoubleOutlinedTextFieldComposable``,
  ``NumericIntOutlinedTextFieldComposable``, ``ScreenHeadlineComposable``,
  ``RoundRefreshButtonComposable``), ``ViewNavigationRoutes``, and
  ``ScreenshotTestHelper``.

Clean Architecture Layer Tree
-----------------------------

Clean Architecture layers are split across ``:shared`` (data & domain) and each
Android feature module (presentation & navigation):

.. code-block:: text

   shared/src/commonMain/kotlin/com/laimburggasse/aquariumcontrol/<feature>/
   ├── data/
   │   ├── di/                       // kotlin-inject data bindings
   │   ├── local/                    // Room DAOs & entities (where cached)
   │   ├── remote/
   │   │   ├── dto/                  // Serializable DTOs (<Name>Dto / <Name>Import.kt)
   │   │   ├── <Name>ApiService.kt   // Ktor API service interface
   │   │   ├── Ktor<Name>ApiService.kt // Concrete Ktor HTTP client implementation
   │   │   └── <Name>Reader.kt       // GET request helper / wrapper
   │   └── repository/
   │       └── <Name>RepositoryImpl.kt // Concrete repository implementation
   └── domain/
       ├── model/                    // Domain models (<Name>.kt)
       └── repository/               // Repository interfaces used by ViewModels

   <feature>/src/main/kotlin/com/laimburggasse/aquariumcontrol/<feature>/
   └── presentation/
       ├── entry/                    // Entry screen of the feature
       ├── <components>/             // Reusable composables within the feature
       ├── <screen>/
       │   ├── <Name>Screen.kt       // Full-screen composable
       │   ├── <Name>Composable.kt   // Sub-element composables
       │   ├── <Name>UiEvent.kt      // Sealed interface: Composable -> ViewModel intents
       │   ├── <Name>UiState.kt      // Immutable state rendered by the composable
       │   └── <Name>ViewModel.kt    // ViewModel exposing StateFlow<UiState>
       └── navigation/
           ├── <Feature>NavigationEvent.kt // Sealed class of module navigation intents
           └── <Feature>Navigator.kt       // NavHostController extension functions

Modular & Event-Driven Screen Navigation
----------------------------------------

Screen navigation is controlled by a ``NavHostController`` created in
``MainActivity`` via ``rememberNavController``. Each feature module defines its
own ``NavHostController`` extension functions in
``<feature>/presentation/navigation/<Feature>Navigator.kt``, accepting a
module-specific sealed class ``<Feature>NavigationEvent``.

* Navigation functions are invoked inside the ``NavHost`` lambdas in
  ``MainActivity`` and passed down to composables as plain callbacks so
  composables stay decoupled from ``NavHostController``.
* Routes and embedded navigation arguments are centralized in
  ``ViewNavigationRoutes`` inside ``:common``.

Example Workflow for Adding API Communication
=============================================

Using ``RefillState`` as a concrete example:

#. **Shared KMP layer** (``:shared``):

   * Create the domain model ``RefillState`` (``enum``) and response wrapper
     ``RefillStateResponse``.
   * Add JSON property keys in ``WebApiParams`` and endpoint paths in
     ``WebApiUrls``.
   * Define ``RefillStateApiService`` and implement the Ktor request in
     ``KtorRefillStateApiService`` (plus ``RefillStateReader`` if used).
   * Update ``RefillRepository`` and ``RefillRepositoryImpl`` to expose a
     ``Flow`` / ``StateFlow`` of ``DataFetchResult<RefillState>`` and a refresh
     trigger.
   * Bind any new services or repositories in ``RefillDataModule``
     (``kotlin-inject``).

#. **Android Presentation layer** (``:refill`` & ``:app``):

   * Add ``RefillStateUiState``, extend ``RefillUiEvent`` with a refresh event,
     and map the repository flow in ``RefillViewModel``.
   * Add ``RefillStateComposable`` and integrate it into ``RefillScreen``
     (handling ``Success``, error text, ``CircularProgressIndicator`` for
     loading, and ``PullToRefreshBox``).
   * Wire ``RefillUiState`` into ``MainActivity``, previews, and screen tests.

#. **Verification:**

   * Add/update unit tests for the repository (mocking ``*ApiService``) and
     ViewModel (using ``MockK`` and ``Turbine``).
   * Add/update Compose preview screenshot tests and instrumented tests for the
     new composable (see :doc:`verification`).

Building
========

Sync Gradle and build in Android Studio, or run via CLI:

.. code-block:: bash

   ./gradlew :shared:assemble      # Assemble the Shared KMP module
   ./gradlew :app:assembleDebug    # Build debug APK

Release Procedure
=================

#. Update ``versionCode`` and ``versionName`` in ``app/build.gradle.kts``.
#. Create a release branch (``release/<version>``), check it out, commit, and
   push.
#. Switch to the ``release`` build variant.
#. Build and generate a signed Android App Bundle (``.aab``).
#. Upload the signed bundle to the Google Play Console.
