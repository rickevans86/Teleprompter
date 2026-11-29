# Project state

Snapshot on 2026-11-29 from main and the changes for [issue #18](https://github.com/rickevans86/Teleprompter/issues/18).

- Teleprompter supports an offline script library, synchronized host and client playback, and optional host voice scrolling. Up to three clients can connect by scanning a QR code on the same Wi-Fi network or phone hotspot.
- Claude's [PR #5](https://github.com/rickevans86/Teleprompter/pull/5), [PR #6](https://github.com/rickevans86/Teleprompter/pull/6), [PR #8](https://github.com/rickevans86/Teleprompter/pull/8), and [PR #10](https://github.com/rickevans86/Teleprompter/pull/10) are merged in main. They fix Android SDK setup, add a startup update check, and add a signed release pipeline and in-app updater.
- Rick confirmed phone-hotspot Wi-Fi worked. Codex removed Bluetooth per Rick’s request and added the launcher and home logo and a Settings QR for the latest APK download.
- The home, script editor, live controls, Wi-Fi pairing, and Settings share a Material 3 theme and use side-by-side cards where space allows. The client’s immersive script display retains its dedicated layout.
- The automated release version code is the workflow run number plus 2. v1.1.15 published Follow words. The download URL uses the original asset name, `Telepromptor.apk`, to keep existing QR codes valid.
- Added local TXT and Markdown import from Files and Android Share, draft replacement confirmation, and a word count and reading-time estimate.
- Added an optional English Follow words mode driven by Android’s on-device speech recognizer. Clients render the same script offset at their own line wrapping.
- The host preview and clients skip empty and whitespace-only lines during playback. Original scripts keep their formatting, and Follow words maps source offsets to the displayed text.
- Authorized changes go directly to main. GitHub Issues track assignments and status, and [AGENTS.md](../AGENTS.md) records project commands and collaboration rules.

[Latest release](https://github.com/rickevans86/Teleprompter/releases/latest)
