======================
Android App Components
======================

Software module (``sw_mod`` / ``MOD__``) and Gradle-module component inventory
(``comp`` / ``COMP__``) for ``aquariumcontrol-android``, mirroring
``settings.gradle.kts`` 1:1.

.. sw_mod:: AquariumControl Android App & Shared KMP Module
   :id: MOD__android
   :repo: aquariumcontrol-android
   :language: kotlin
   :status: valid
   :safety: none
   :security: YES
   :consists_of: COMP__android__shared_kmp, COMP__android__app, COMP__android__common, COMP__android__controller, COMP__android__overview, COMP__android__timedata, COMP__android__balling, COMP__android__feed, COMP__android__heating, COMP__android__ventilation, COMP__android__refill, COMP__android__schedule, COMP__android__info
   :implements: INT__kmp_shared_bridge
   :uses: INT__rest_api
   :version: 1

   Multi-module Kotlin / Jetpack Compose Android client and cross-platform
   Kotlin Multiplatform (``:shared``) data & domain library shared with the
   native iOS application.

.. comp:: Shared KMP Data & Domain Module (:shared)
   :id: COMP__android__shared_kmp
   :repo: aquariumcontrol-android
   :language: kotlin
   :status: valid
   :safety: none
   :security: YES
   :belongs_to: FEAT__remote_ui
   :implements: INT__kmp_shared_bridge
   :uses: INT__rest_api
   :version: 1

   Cross-platform Kotlin Multiplatform module (``:shared``) owning Ktor REST
   API transport, Room KMP local database (controller profiles & paginated
   history cache), DataStore session preferences, heating/ventilation sanity
   checks, all 15 domain repositories, and the ``IosComponent`` DI bridge.

.. comp:: Android Application Shell & Navigation Host (:app)
   :id: COMP__android__app
   :repo: aquariumcontrol-android
   :language: kotlin
   :status: valid
   :safety: none
   :security: NO
   :belongs_to: FEAT__remote_ui
   :uses: INT__kmp_shared_bridge
   :version: 1

   Entry module (``:app``) providing ``AquariumControlApplication`` (``kotlin-inject``
   graph root) and single-activity ``MainActivity`` hosting the Compose ``NavHost``.

.. comp:: Android Common UI & Routing Module (:common)
   :id: COMP__android__common
   :repo: aquariumcontrol-android
   :language: kotlin
   :status: valid
   :safety: none
   :security: NO
   :belongs_to: FEAT__remote_ui
   :version: 1

   Shared Android Compose presentation library (``:common``) containing
   ``MainScaffold``, main drop-down navigation menu, ``GenericHistoryScreen`` /
   ``HistoryViewModel``, Material theme, numeric input composables,
   ``ViewNavigationRoutes``, and ``ScreenshotTestHelper``.

.. comp:: Controller Profile Management UI (:controller)
   :id: COMP__android__controller
   :repo: aquariumcontrol-android
   :language: kotlin
   :status: valid
   :safety: none
   :security: YES
   :belongs_to: FEAT__remote_ui
   :uses: INT__kmp_shared_bridge
   :version: 1

   Multi-controller profile selection (with default auto-navigation countdown),
   profile creation with address validation, and profile editing screens.

.. comp:: Live Overview Dashboard UI (:overview)
   :id: COMP__android__overview
   :repo: aquariumcontrol-android
   :language: kotlin
   :status: valid
   :safety: none
   :security: NO
   :belongs_to: FEAT__remote_ui
   :uses: INT__kmp_shared_bridge
   :version: 1

   Live overview dashboard (``:overview``) presenting a two-row, six-tile
   telemetry and actuator layout (water temperature, pH, conductivity, water
   level, heating, and ventilation) with status-colored borders, update
   timestamp, lifecycle-aware 10-second polling, and pull-to-refresh.

.. comp:: 24-Hour Time-Series Telemetry UI (:timedata)
   :id: COMP__android__timedata
   :repo: aquariumcontrol-android
   :language: kotlin
   :status: valid
   :safety: none
   :security: NO
   :belongs_to: FEAT__remote_ui
   :uses: INT__kmp_shared_bridge
   :version: 1

   Historical 24-hour sensor telemetry visualization module (``:timedata``).

.. comp:: Balling Mineral Dosing UI (:balling)
   :id: COMP__android__balling
   :repo: aquariumcontrol-android
   :language: kotlin
   :status: valid
   :safety: none
   :security: NO
   :belongs_to: FEAT__remote_ui
   :uses: INT__kmp_shared_bridge
   :version: 1

   Balling dosing overview, per-pump dosing volume editor, and paginated dosing
   history screens (``:balling``).

.. comp:: Automated Feeding & Schedule UI (:feed)
   :id: COMP__android__feed
   :repo: aquariumcontrol-android
   :language: kotlin
   :status: valid
   :safety: none
   :security: NO
   :belongs_to: FEAT__remote_ui
   :uses: INT__kmp_shared_bridge
   :version: 1

   Feed profile list, profile creation, 10-phase visual editor, immediate
   remote execution, feed schedule management, and paginated feed log screens
   (``:feed``).

.. comp:: Heating Configuration & Statistics UI (:heating)
   :id: COMP__android__heating
   :repo: aquariumcontrol-android
   :language: kotlin
   :status: valid
   :safety: none
   :security: NO
   :belongs_to: FEAT__remote_ui
   :uses: INT__kmp_shared_bridge
   :version: 1

   Heating temperature threshold configuration with domain sanity-check
   feedback and daily energy/runtime statistics charts (``:heating``).

.. comp:: Surface Ventilation Configuration UI (:ventilation)
   :id: COMP__android__ventilation
   :repo: aquariumcontrol-android
   :language: kotlin
   :status: valid
   :safety: none
   :security: NO
   :belongs_to: FEAT__remote_ui
   :uses: INT__kmp_shared_bridge
   :version: 1

   Surface ventilation temperature threshold configuration with domain
   sanity-check validation feedback (``:ventilation``).

.. comp:: Fresh Water Refill Monitoring & Control UI (:refill)
   :id: COMP__android__refill
   :repo: aquariumcontrol-android
   :language: kotlin
   :status: valid
   :safety: none
   :security: NO
   :belongs_to: FEAT__remote_ui
   :uses: INT__kmp_shared_bridge
   :version: 1

   Live refill controller state display, remote ``start``/``stop``/``reset``
   action buttons, and paginated refill history screens (``:refill``).

.. comp:: Actuator Schedule Configuration UI (:schedule)
   :id: COMP__android__schedule
   :repo: aquariumcontrol-android
   :language: kotlin
   :status: valid
   :safety: none
   :security: NO
   :belongs_to: FEAT__remote_ui
   :uses: INT__kmp_shared_bridge
   :version: 1

   Daily actuator operation window editor for Balling, refill, ventilation, and
   heating (``:schedule``).

.. comp:: Application Info & Licenses UI (:info)
   :id: COMP__android__info
   :repo: aquariumcontrol-android
   :language: kotlin
   :status: valid
   :safety: none
   :security: NO
   :belongs_to: FEAT__remote_ui
   :version: 1

   Application metadata and open-source dependency license viewer (``:info``).
