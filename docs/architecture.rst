===================================
Android & Shared KMP Architecture
===================================

Component-level architecture view (``comp_arc``) describing the multi-module
Gradle structure and the shared Kotlin Multiplatform (KMP) Clean Architecture
layering consumed by both Android and iOS.

.. comp_arc:: Android Multi-Module & Shared KMP Layer Architecture
   :id: COMP_ARC__android__kmp_and_module_architecture
   :view_type: static
   :status: valid
   :belongs_to: MOD__android
   :uses: INT__rest_api, INT__kmp_shared_bridge
   :fulfils: SW_REQ__android__kmp_controller_profiles_and_session, SW_REQ__android__kmp_ktor_rest_transport, SW_REQ__android__kmp_paginated_history_cache, SW_REQ__android__kmp_ios_bridge_export, SW_REQ__android__app_navigation_shell
   :version: 1

   ``aquariumcontrol-android`` isolates all networking, local caching,
   multi-controller session management, and domain validation inside the
   cross-platform ``:shared`` KMP module so that Android (Jetpack Compose) and
   iOS (SwiftUI) share a single source of truth:

   .. uml:: diagrams/android_kmp_architecture.puml
      :align: center

   * **Android UI Modules** (``:app``, ``:common``, and 10 feature modules)
     depend on ``:shared`` via standard Gradle project dependencies, observing
     reactive ``StateFlow`` streams in MVVM ViewModels wired by ``kotlin-inject``.
   * **iOS Consumer** (``aquariumcontrol-ios``) compiles ``:shared`` into a
     native Apple Framework (``SharedAquariumControl``) and accesses all
     repositories via ``IosComponentFactory`` across :need:`INT__kmp_shared_bridge`.
   * **Data Layer** inside ``:shared`` combines Ktor HTTP/Basic-Auth clients
     (``WebApiUrls`` → :need:`INT__rest_api`), Room KMP (controller profiles
     and date-paged history logs via ``HistoryRemoteMediator``), and DataStore
     (default controller profile ID).
