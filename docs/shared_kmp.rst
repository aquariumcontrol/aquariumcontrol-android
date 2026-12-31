=================
Shared KMP Module
=================

.. note::
   Component specification, cross-platform software requirements, and
   auto-extracted Kotlin traces for ``:shared`` live under
   :need:`COMP__android__shared_kmp` (:doc:`requirements/shared_kmp`),
   implementing :need:`INT__kmp_shared_bridge` and
   :need:`COMP_ARC__android__kmp_and_module_architecture`.

Overview
========

The **Shared KMP Module** (``:shared`` in ``aquariumcontrol-android``) is the
core of the mobile Aquarium Control applications, implemented using
`Kotlin Multiplatform (KMP) <https://kotlinlang.org/docs/multiplatform.html>`_.
It encapsulates the entire data layer, business logic, and REST network
communication so code is written once and shared natively across both Android
and iOS.

Architecture
============

The shared module follows Clean Architecture, serving as the Data and Domain
layer for the MVVM (Model-View-ViewModel) presentation layers:

* **Domain Layer:** Contains the core entities (e.g., ``FeedProfile``,
  ``HeatingSetVals``, ``OverviewData``) and repository interfaces defining the
  contracts used by platform UIs.
* **Data Layer:** Contains concrete repository implementations:

  * **Networking:** Uses `Ktor <https://ktor.io/>`_ for all REST API
    communication (:need:`INT__rest_api`).
  * **Persistence:** Uses `Room <https://developer.android.com/training/data-storage/room>`_
    (KMP compatible) for local relational data storage (history logs and
    controller profiles) and
    `DataStore <https://developer.android.com/topic/libraries/architecture/datastore>`_
    for lightweight preferences (such as the default server profile ID).

* **Reactive State:** Exposed to presentation layers exclusively via Kotlin
  Coroutines and ``StateFlow`` / ``SharedFlow`` as a single source of truth.
* **Dependency Injection:** Managed cross-platform using
  `kotlin-inject <https://github.com/evant/kotlin-inject>`_, providing
  compile-time safe dependency graphs for both Android (``AppComponent``) and
  iOS (``IosComponent``).

Functional Domains
==================

* **Overview:** Real-time polling of sensors (temperature, pH, conductivity,
  tank levels) and actuator states.
* **Controller Profile & Session:** Manages connection details (host, port,
  credentials) for multiple aquariums and tracks the active session.
* **Schedule:** Global management of time-based actuator operation windows.
* **TimeData (Telemetry):** Paged and real-time sensor telemetry over time.
* **Heating:** Switch-on/switch-off thresholds and daily heating energy/runtime
  statistics.
* **Ventilation:** Surface ventilation thresholds and hysteresis sanity checks.
* **Feed:** Multi-phase feeding profile creation, schedule execution, and
  historical event logs.
* **Balling (Dosing):** Dosing pump volume configuration and historical dosing
  logs.
* **Refill:** Manual control triggers (``start``, ``stop``, ``reset``) and
  historical Auto Top-Off (ATO) logs.

Android Integration
===================

On Android, the shared module is consumed as a standard Gradle project
dependency.

1. Gradle Configuration
-----------------------

In ``:app`` and feature modules, include ``:shared`` in ``build.gradle.kts``:

.. code-block:: kotlin

   dependencies {
       implementation(project(":shared"))
   }

2. Dependency Injection
-----------------------

``AppComponent`` in ``:app`` inherits from ``SharedModule`` defined in KMP:

.. code-block:: kotlin

   @Component
   @ApplicationScope
   abstract class AppComponent(
       @get:Provides val context: Context
   ) : SharedModule { ... }

3. Initialization
-----------------

The graph is initialized once in the custom Android ``Application`` class:

.. code-block:: kotlin

   class AquariumControlApplication : Application() {
       lateinit var appComponent: AppComponent
       override fun onCreate() {
           super.onCreate()
           appComponent = AppComponent::class.create(this)
       }
   }

Android ViewModels inject and observe the ``StateFlow`` properties from the
shared repositories directly.

iOS Integration
===============

On iOS, ``:shared`` is compiled into a native Apple Framework
(``SharedAquariumControl.framework``) using the Kotlin Multiplatform Gradle
plugin and embedded into the Xcode project.

1. Xcode Build Phase
--------------------

The Xcode project runs a build phase script
(``:shared:embedAndSignAppleFrameworkForXcode``) to compile and embed the
Kotlin framework automatically during standard Xcode builds.

2. Swift Dependency Injection Bridge
------------------------------------

Because Swift cannot evaluate Kotlin's ``@Inject`` annotations directly,
``:shared`` exposes ``IosComponent`` and a factory function. In Swift,
``DependencyInjection.shared`` wraps this component and exposes repositories to
SwiftUI:

.. code-block:: swift

   import SharedAquariumControl

   class DependencyInjection {
       static let shared = DependencyInjection()
       private let iosComponent: IosComponent

       // Repositories exposed to Swift
       let overviewRepository: OverviewRepository
       let heatingSetValsRepository: HeatingSetValsRepository
       // ...

       private init() {
           self.iosComponent = IosComponentFactoryKt.createIosComponent()
           self.overviewRepository = iosComponent.overviewRepository
           self.heatingSetValsRepository = iosComponent.heatingSetValsRepository
           // ...
       }
   }

3. Flow Collection in Swift
---------------------------

To consume Kotlin ``StateFlow`` streams in SwiftUI, the iOS app uses a custom
``FlowCollector`` wrapper class inside ``Task`` blocks to update
``@Observable`` properties:

.. code-block:: swift

   Task {
       self.repository.heatingSetValsFlow.collect(
           collector: FlowCollector<DataFetchResult<HeatingSetVals>> { [weak self] result in
               self?.handleResult(result)
           }
       )
   }

This keeps SwiftUI views reactive to background network syncs and database
changes inside the KMP layer.
