========================================
Android Presentation & App Requirements
========================================

Capability-level software requirements (``sw_req``) allocated 1:1 across the
twelve Android Jetpack Compose and application modules under
:need:`MOD__android`.

.. sw_req:: Provide Single-Activity Modular Compose Navigation Host
   :id: SW_REQ__android__app_navigation_shell
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__app
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: demonstration
   :tags: needs_impl
   :version: 1

   ``MainActivity`` in ``:app`` shall initialize the ``kotlin-inject`` graph
   and host the Compose ``NavHost``, wiring all feature screens through
   event-driven navigation callbacks so screens stay decoupled from
   ``NavHostController``.

.. sw_req:: Provide Shared Compose Scaffold, Theme, History View, and Routes
   :id: SW_REQ__android__common_ui_framework
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__common
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: inspection
   :tags: needs_impl
   :version: 1

   ``:common`` shall supply the shared ``MainScaffold``, navigation drop-down
   menu, Material theme, reusable ``GenericHistoryScreen`` /
   ``HistoryViewModel``, numeric input fields, and centralized
   ``ViewNavigationRoutes`` constants.

.. sw_req:: Manage Multiple Controller Profiles and Default Auto-Selection
   :id: SW_REQ__android__ui_controller_management
   :reqtype: Functional
   :safety: none
   :security: YES
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__controller
   :derived_from: SYS_REQ__api__authenticate_requests
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``:controller`` shall allow operators to list, select (with automatic
   countdown navigation to the configured default controller), add (with server
   address validation), and edit controller connection profiles.

.. sw_req:: Display Live Aquarium Overview Dashboard with Pull-to-Refresh
   :id: SW_REQ__android__ui_overview_dashboard
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__overview
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``:overview`` shall render the selected controller profile, live water
   temperature, pH, conductivity, water level, heating, and ventilation states
   from ``OverviewViewModel`` in a two-row, six-tile layout with symbols, Light
   and Dark theme support, status-colored borders (green when water level is
   ``HIGH``, yellow when water level is ``LOW``, red when heating is ``ON``,
   and blue when ventilation is ``ON``), an update timestamp, lifecycle-aware
   10-second polling without full-screen loading flicker, and pull-to-refresh
   handling.

.. sw_req:: Visualize 24-Hour Sensor Telemetry Trends
   :id: SW_REQ__android__ui_timedata_charts
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__timedata
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``:timedata`` shall observe ``TimeDataViewModel`` and plot 24-hour sensor
   telemetry series with empty, loading, and error UI states.

.. sw_req:: Display, Edit, and Execute Balling Dosing Profiles and History
   :id: SW_REQ__android__ui_balling_manager
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__balling
   :derived_from: SYS_REQ__api__expose_telemetry_and_config, SYS_REQ__mineral__execute_manual_dosing
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``:balling`` shall present Balling pump profiles (``BallingProfilesViewModel``),
   allow editing individual pump dosing volumes and triggering immediate manual
   execution of the currently edited profile (``BallingProfileEditViewModel``),
   and display paginated Balling dosing history including each entry's
   ``aborted`` status rendered as ``no`` (``false``) or ``yes`` (``true``).

.. sw_req:: Manage Feed Profiles, Phase Visualization, Execution, and Schedule UI
   :id: SW_REQ__android__ui_feed_manager
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__feed
   :derived_from: SYS_REQ__api__expose_telemetry_and_config, SYS_REQ__food__execute_remote_profile
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``:feed`` shall provide screens and ViewModels for browsing feed profiles,
   creating uniquely named profiles, editing all ten pause/feed phases with
   visual timeline feedback, triggering remote feed execution, editing feed
   schedules, and viewing paginated feed history including each entry's
   ``aborted`` status rendered as ``no`` (``false``) or ``yes`` (``true``).

.. sw_req:: Configure Heating Setpoints and Display Heating Statistics
   :id: SW_REQ__android__ui_heating_manager
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__heating
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``:heating`` shall present heating temperature thresholds with inline
   sanity-check validation feedback (``HeatingSetValsViewModel``) and daily
   heating energy/runtime statistics (``HeatingStatsViewModel``).

.. sw_req:: Configure Surface Ventilation Setpoints with Validation Feedback
   :id: SW_REQ__android__ui_ventilation_manager
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__ventilation
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``:ventilation`` shall present surface ventilation switch-on and switch-off
   temperature thresholds through ``VentilationSetValsViewModel`` and surface
   validation errors whenever sanity checks fail.

.. sw_req:: Display Refill State, Remote Controls, and Refill History
   :id: SW_REQ__android__ui_refill_manager
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__refill
   :derived_from: SYS_REQ__water__reset_errors_remotely, SYS_REQ__water__start_remotely, SYS_REQ__water__stop_remotely
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``:refill`` shall display the live refill controller state via
   ``RefillViewModel``, provide controls to dispatch ``start``, ``stop``, and
   ``reset`` commands with refresh support, and navigate to paginated refill
   history including each entry's ``aborted`` status rendered as ``no``
   (``false``) or ``yes`` (``true``).

.. sw_req:: Configure Daily Actuator Operation Schedules
   :id: SW_REQ__android__ui_schedule_manager
   :reqtype: Functional
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__schedule
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: unit_test
   :tags: needs_impl, needs_utest
   :version: 1

   ``:schedule`` shall display and edit daily active windows for Balling,
   refill, ventilation, and heating through ``ScheduleViewModel`` with save and
   reset actions.

.. sw_req:: Display Application Information and Open-Source Licenses
   :id: SW_REQ__android__ui_info_and_licenses
   :reqtype: Operational
   :safety: none
   :security: NO
   :status: valid
   :repo: aquariumcontrol-android
   :satisfied_by: COMP__android__info
   :derived_from: SYS_REQ__api__expose_telemetry_and_config
   :verification_method: inspection
   :tags: needs_impl
   :version: 1

   ``:info`` shall display application metadata and third-party open-source
   license attributions via ``InfoScreen``.
