# Desktop DEV 169 — Update manager

- Preserve strict dependency/runtime checks, but distinguish versioned FocusFlow JARs from dependencies. Stale application JARs are left in the old app-directory backup and excluded from the staged application.
- Add verified in-app full Windows ZIP fallback (explicit user confirmation). Stage only package-owned paths, verify SHA-256, retain installed application backup, restart and attempt rollback on early launch failure. Data in LOCALAPPDATA/FocusFlow is not replaced by the helper.
- Render release notes as headings, bullets and plain text, with version cards, progress and collapsible error details. Support Portuguese and English. DEV-only update-dialog preview in Settings > About; preview cannot download or install.
- Reject extra versioned application JARs in generated incremental packages. Keep the public version unchanged.
- Regression assertions for stale JAR, genuine dependency changes, full ZIP extraction/path traversal, release checksums and release notes passed on Java 21 using a stub for GitHubUpdates. Main.java Java 21 syntax parsed successfully. Windows PowerShell helper, Maven/JavaFX compilation, visual layout, packaged upgrade/rollback and actual user-data migration have not been tested in this environment. Test on Windows before publishing.
- Already distributed clients use their existing updater. A client that cannot apply the incremental update must first install a clean full package; publishing this code cannot change its running updater retroactively.
