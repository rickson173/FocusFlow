# BUILD 128 — Synchronization startup responsiveness
- Serialize automatic network startup, TLS identity, discovery, and shutdown on the network worker.
- Load panel diagnostics on the worker; render on JavaFX only.
- Skip first automatic apply when the initial pending queue is empty at the observed revision.
- Disable the toggle during lifecycle transitions; explicit address selection retained for ambiguous networks.
- Log network and diagnostics timings to stderr and display last network duration.
- Actual remote application remains on JavaFX to preserve existing model consistency. Shared database locks may still cause contention.
- No schema, protocol or public release changes.
- Java syntax parsed with JDK 21; full JavaFX compilation and Windows runtime testing pending.
