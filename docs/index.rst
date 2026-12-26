============================
aquariumcontrol-android Docs
============================

Component-level architecture, software requirements (``sw_req``), auto-extracted
Kotlin implementation & JUnit test traces (``code_impl``, ``test_case``), and
verification overview for ``aquariumcontrol-android`` (including the
cross-platform ``:shared`` KMP module consumed by both Android and iOS).

This directory contains pure Sphinx-Needs RST sources without requiring a local
Python or Sphinx installation inside ``aquariumcontrol-android``. It is
aggregated and built centrally by ``aquariumcontrol-doc`` (Option B).

.. toctree::
   :maxdepth: 2

   components
   architecture
   developer_guide
   shared_kmp
   requirements/index
   generated_traces
   verification
