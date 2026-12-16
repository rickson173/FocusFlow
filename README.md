<div align="center">

# FocusFlow

**Your time, your pace.**

A free, open-source, local-first productivity workspace for Windows.

[![Latest release](https://img.shields.io/github/v/release/rickson173/FocusFlow?color=8b5cf6&label=release)](https://github.com/rickson173/FocusFlow/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-2ea44f.svg)](LICENSE)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![JavaFX](https://img.shields.io/badge/UI-JavaFX-7c3aed)
![Windows](https://img.shields.io/badge/Platform-Windows-0078d4)
[![Downloads](https://img.shields.io/github/downloads/rickson173/FocusFlow/total?color=8b5cf6)](https://github.com/rickson173/FocusFlow/releases)

[**Download for Windows**](https://github.com/rickson173/FocusFlow/releases/latest) · [Android companion](https://github.com/rickson173/FocusFlow-Mobile) · [Report an issue](https://github.com/rickson173/FocusFlow/issues)

</div>

## About

FocusFlow brings focused work, planning and progress tracking together in one desktop application. It is designed for people who want to organize their time without relying on a cloud account or a subscription.

The project is built around a simple idea: productivity should be personal, flexible and accessible. Start a focus session, work toward meaningful goals, review your progress and customize the workspace to suit your routine.

FocusFlow is also an independent software engineering portfolio project, built and maintained in public. It is free to use and is intended to remain free and open source.

## Features

| Area | What you can do |
| --- | --- |
| Focus | Run customizable Pomodoro-style focus sessions, pause or resume the timer, and use a floating timer or notifications. |
| Tasks & goals | Organize work by category, priority and deadline; create tasks and goals from templates and track progress over time. |
| Planning | Schedule activities with the integrated calendar. |
| Dashboard | Review productivity indicators, active goals, upcoming tasks and focus statistics. |
| Consistency | Visualize activity over time with a calendar-style heatmap. |
| History | Browse focus sessions grouped by day, search records and filter by dates, goals and categories. |
| Personalization | Choose themes, custom category colors and icons, and interact with a virtual slime companion. |
| Desktop experience | Use the Windows system tray, configurable notifications and an interface available in English and Brazilian Portuguese. |
| Data management | Create and restore local backups and work offline without a mandatory account. |
| Mobile companion | Pair with the Android app through a QR code or local device discovery and synchronize supported data over the local network. |

## Download and install

1. Open the [latest release](https://github.com/rickson173/FocusFlow/releases/latest).
2. Download the full Windows package named `FocusFlow-<version>-Windows.zip`.
3. Extract the entire archive into a folder of your choice.
4. Open `FocusFlow.exe` from the extracted folder.

The complete Windows package includes its Java runtime. You do not need to install Java, Maven or an IDE to run it.

The `Update.zip` release asset is intended for the application's update mechanism, not for a first-time installation. Existing installations can check for updates within FocusFlow. If an older updater cannot install an update, use the full Windows package in a new folder instead. Back up your data before upgrading, especially when moving from an older release.

## Privacy and local-first design

- Productivity data is stored locally by default.
- Core productivity features work without an internet connection.
- No mandatory cloud account or subscription is required.
- Optional device synchronization uses the local network; the project implements encrypted transport for this feature.
- Internet access is needed for GitHub release downloads and online update checks.

On Windows, the application stores its data under `%LOCALAPPDATA%/FocusFlow`. The application folder and the user data folder are separate. Use the built-in backup and restore tools to keep a separate copy of important data.

## Technology

| Technology | Purpose |
| --- | --- |
| Java 21 | Desktop application and core logic |
| JavaFX | Desktop interface, styling and custom graphics |
| Maven | Dependency management and builds |
| SQLite | Local data persistence |
| TLS / Bouncy Castle | Secure communication for device synchronization |
| ZXing | QR code pairing |
| jpackage | Windows distribution with an included Java runtime |
| GitHub Actions | Automated release packaging |

The Android companion is maintained in its own repository: [FocusFlow Mobile](https://github.com/rickson173/FocusFlow-Mobile).

## Build from source

Requirements: Git, JDK 21 and Apache Maven.

```bash
git clone https://github.com/rickson173/FocusFlow.git
cd FocusFlow
mvn javafx:run
```

Windows is the currently supported desktop distribution target. Other platforms are not officially supported at this time.

## Project status

FocusFlow is under active development. The Desktop application is the primary focus of the project, while the Android companion continues to evolve separately.

The current development priorities are reliability, update and backup safety, interface consistency, documentation and synchronization improvements. Some features, especially updates from older versions and cross-device synchronization, are still being refined and tested.

For published changes, see [GitHub Releases](https://github.com/rickson173/FocusFlow/releases). Development commits may contain changes that are not yet available in a public release.

## Contributing

Bug reports, feedback and pull requests are welcome. If you encounter a problem, please include the application version, your Windows version, steps to reproduce the issue and relevant logs or screenshots, with personal information removed.

- [Report a bug or suggest an improvement](https://github.com/rickson173/FocusFlow/issues)
- [Browse pull requests](https://github.com/rickson173/FocusFlow/pulls)
- [View releases](https://github.com/rickson173/FocusFlow/releases)

If FocusFlow is useful to you, consider starring the repository. It helps other people discover the project.

## License

FocusFlow is distributed under the [MIT License](LICENSE). You are free to use, study, modify and redistribute the software under the terms of that license.

---

<div align="center">

Developed and maintained by [Rickson Kaue](https://github.com/rickson173).

**Free. Open source. Your time, your pace.**

</div>
