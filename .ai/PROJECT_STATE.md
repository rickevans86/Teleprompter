# Project state

Snapshot on 2026-11-29 from main and the changes for [issue #11](https://github.com/rickevans86/Teleprompter/issues/11).

- Telepromptor supports an offline script library, synchronized host and client playback, and optional host voice scrolling. Clients can connect over Bluetooth Classic or by scanning a QR code on the same local Wi-Fi network or hotspot. Both routes share the three-client limit.
- Claude's [PR #5](https://github.com/rickevans86/Teleprompter/pull/5), [PR #6](https://github.com/rickevans86/Teleprompter/pull/6), [PR #8](https://github.com/rickevans86/Teleprompter/pull/8), and [PR #10](https://github.com/rickevans86/Teleprompter/pull/10) are merged in main. They fix Android SDK setup, add a startup update check, and add a signed release pipeline and in-app updater.
- The automated release version code is the workflow run number plus 2 to exceed the earlier APK. The latest published GitHub release was v1.1.0 at the time of this snapshot. Android and release jobs for the integrated changes were queued.
- Authorized changes go directly to main. GitHub Issues track assignments and status, and [AGENTS.md](../AGENTS.md) records project commands and collaboration rules.

[Latest release](https://github.com/rickevans86/Teleprompter/releases/latest) · [Integrated release run](https://github.com/rickevans86/Teleprompter/actions/runs/46201061434)
