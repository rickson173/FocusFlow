# BUILD 122 — Calendar performance
- Replaces the year dropdown (up to 9,999 entries for task deadlines) with a bounded editable year spinner. Type a year and press Enter; arrows also work.
- Reuses 42 day buttons while navigating months; no repeated grid reconstruction or calendar fade/shadow.
- Keeps date bounds, locale, ISO persistence and confirmation behavior.
- Shared combo box closed cells now use the same converter-aware presentation as popup choices; compact fixed-height list rows and reduced animation.
- No storage, synchronization, release or category changes.
- Java syntax parsed with JDK 21. Full JavaFX compilation and Windows performance testing remain pending.
