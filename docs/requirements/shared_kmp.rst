======================================
Shared KMP Data & Domain Requirements
======================================

Cross-platform software requirements (``sw_req``) implemented inside ``:shared``
(:need:`COMP__android__shared_kmp`) and shared natively by both the Android and
iOS applications via :need:`INT__kmp_shared_bridge`.

.. sw_req:: Persist Multi-Controller Profiles and Active Session State
   :id: SW_REQ__android__kmp_controller_profiles_and_session
   :reqtype: Functional
   :safety: none
   :security: YES
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__shared_kmp
   :derived_from: SYS_REQ__api__authenticate_requests
   :verification_method: unit_test
   :tags: needs_impl
   :version: 1

   ``:shared`` shall persist multiple aquarium controller connection profiles
   (name, address, port, credentials) in the local Room KMP database
   (``ServerProfileRepositoryImpl``), store the default controller profile ID
   in DataStore, and manage active controller selection via
   ``SessionManagerImpl`` so all repositories reactively switch targets.

.. sw_req:: Execute Authenticated Ktor REST Requests with Typed Fetch States
   :id: SW_REQ__android__kmp_ktor_rest_transport
   :reqtype: Interface
   :safety: none
   :security: YES
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__shared_kmp
   :derived_from: SYS_REQ__api__authenticate_requests, SYS_REQ__api__expose_telemetry_and_config
   :verification_method: unit_test
   :tags: needs_impl
   :version: 1

   ``:shared`` shall execute all backend HTTP requests using Ktor
   (``CommonNetwork`` / ``WebApiUrls``) with Base64 HTTP Basic Authentication
   headers derived from the active controller profile and wrap repository
   emissions in ``DataFetchResult`` (``Loading``, ``Success``, ``Empty``,
   ``Error``).

.. sw_req:: Synchronize and Cache Paginated History Logs Locally
   :id: SW_REQ__android__kmp_paginated_history_cache
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__shared_kmp
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: unit_test
   :tags: needs_impl
   :version: 1

   ``:shared`` shall fetch earliest log dates (``load_*_log_start``) and
   per-day log pages (``load_*_log&date=...``) through
   ``HistoryRemoteMediator`` and cache records — including the boolean
   ``aborted`` flag — in local Room tables (with schema migration preserving
   existing controller profiles) for Balling, Feed, and Refill history
   repositories.

.. sw_req:: Fetch and Stream Live Overview Telemetry
   :id: SW_REQ__android__kmp_overview_repository
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__shared_kmp
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``OverviewRepositoryImpl`` shall fetch ``load_overview_signals`` for the
   active controller profile, emit ``Loading`` followed by ``Success`` or
   ``Error`` via ``StateFlow``, and support explicit refresh requests.

.. sw_req:: Fetch and Stream 24-Hour Sensor Time-Series Telemetry
   :id: SW_REQ__android__kmp_timedata_repository
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__shared_kmp
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``TimeDataRepositoryImpl`` shall fetch ``load_time_data`` for the active
   controller profile, expose typed telemetry samples through ``StateFlow``,
   and emit ``Error`` on network or API failures.

.. sw_req:: Manage Balling Pump Setpoints and Remote Execution
   :id: SW_REQ__android__kmp_balling_repository
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__shared_kmp
   :derived_from: SYS_REQ__api__expose_telemetry_and_config, SYS_REQ__mineral__execute_manual_dosing
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``BallingProfilesRepositoryImpl`` shall load Balling pump profiles via
   ``load_balling_set_vals``, apply optimistic updates when modifying dosing
   volumes via ``update_balling_set_vals``, trigger immediate manual dosing
   execution for a pump profile via ``execute_balling_profile``, refresh from
   the backend on update success, and emit ``Error`` on failure.

.. sw_req:: Manage Feed Profiles and Remote Feed Execution
   :id: SW_REQ__android__kmp_feed_profiles_repository
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__shared_kmp
   :derived_from: SYS_REQ__api__expose_telemetry_and_config, SYS_REQ__food__execute_remote_profile
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``FeedProfilesRepositoryImpl`` shall load, create, optimistically update,
   delete, look up by ID, and remotely trigger execution of feed profiles
   against the REST API endpoints.

.. sw_req:: Manage Feed Schedule Entries
   :id: SW_REQ__android__kmp_feed_schedule_repository
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__shared_kmp
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``FeedScheduleRepositoryImpl`` shall load, create, optimistically update,
   and delete feed schedule entries via the REST API while emitting reactive
   ``DataFetchResult`` updates.

.. sw_req:: Validate and Persist Heating Temperature Setpoints
   :id: SW_REQ__android__kmp_heating_setpoints_and_sanity
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__shared_kmp
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``HeatingSetValsRepositoryImpl`` and ``heatingSetValsSanityCheck`` shall
   load, locally stage, validate (temperatures within 20.0–30.0 °C and
   ``heatingSwitchOffTemp > heatingSwitchOnTemp``), reset, and remotely persist
   heating setpoints via the REST API.

.. sw_req:: Fetch Daily Heating Energy and Runtime Statistics
   :id: SW_REQ__android__kmp_heating_stats_repository
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__shared_kmp
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``HeatingStatsRepositoryImpl`` shall retrieve daily heating energy,
   ambient/water temperature averages, and runtime statistics via
   ``load_heating_stats`` with refresh and error propagation support.

.. sw_req:: Validate and Persist Ventilation Temperature Setpoints
   :id: SW_REQ__android__kmp_ventilation_setpoints_and_sanity
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__shared_kmp
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``VentilationSetValsRepositoryImpl`` and ``ventilationSetValsSanityCheck``
   shall load, locally stage, validate (allowed temperature range and
   ``ventilationSwitchOnTemp > ventilationSwitchOffTemp``), reset, and remotely
   persist ventilation setpoints via the REST API.

.. sw_req:: Stream Refill State and Dispatch Remote Refill Commands
   :id: SW_REQ__android__kmp_refill_repository
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__shared_kmp
   :derived_from: SYS_REQ__water__reset_errors_remotely, SYS_REQ__water__start_remotely, SYS_REQ__water__stop_remotely
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``RefillRepositoryImpl`` shall fetch live refill controller status via
   ``load_refill_state`` and dispatch ``start``, ``stop``, and ``reset``
   commands via ``set_refill_state``.

.. sw_req:: Stage, Reset, and Persist Actuator Operation Schedules
   :id: SW_REQ__android__kmp_schedule_repository
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__shared_kmp
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``ScheduleRepositoryImpl`` shall load all four actuator operation windows
   via ``load_actuator_schedule``, support local optimistic updates and discard
   via ``reset()``, and persist changes via ``update_actuator_schedule``.

.. sw_req:: Export Shared Repositories and DI Graph to iOS Framework
   :id: SW_REQ__android__kmp_ios_bridge_export
   :reqtype: Interface
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__shared_kmp
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: inspection
   :tags: needs_impl
   :version: 1

   ``:shared`` shall provide ``IosComponent`` and ``createIosComponent()`` in
   ``iosMain`` so Swift code in ``aquariumcontrol-ios`` can instantiate the
   ``kotlin-inject`` graph and observe shared repositories across
   :need:`INT__kmp_shared_bridge`.
