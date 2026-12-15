# Desktop DEV 121 — Categories

- Categories replaces Optional templates on the planning toolbar; templates remain accessible from the category manager and each category card.
- Create, rename, recolor and select from 200 individual vector icons; search icon names in Portuguese or English.
- Existing built-in category IDs remain unchanged; new categories use UUID-based IDs. Delete records a local redirect to an active category or Uncategorized without deleting tasks, goals, sessions or templates. Editing an associated item subsequently writes the resolved ID.
- Tasks, goals and history have category filters. Dashboard and planning cards show the configured icon and color. Custom names are not translated.
- Category metadata is stored separately in `%LOCALAPPDATA%/FocusFlow/categories-local.properties` (or `~/.focusflow` on non-Windows). Copy this file separately when backing up or migrating user data. Existing cross-platform backup and sync formats are unchanged: category definitions and redirects are not synchronized to Mobile. The old Mobile may display an unknown custom ID or use its default category when editing it; avoid editing these categories from Mobile until category sync is implemented.
- Vector artwork attribution in `docs/category-icons-license.txt`. No additional dependencies or fonts.
- Standalone CategoryCatalogTest exercises persistence, stable IDs, rename, redirects and malformed-file protection. JavaFX runtime and Windows visual testing remain pending.
