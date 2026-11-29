# Project state

Snapshot on 2026-11-29 from main and the changes for [issue #12](https://github.com/rickevans86/Teleprompter/issues/12).

- Telepromptor supports an offline script library, synchronized host and client playback, and optional host voice scrolling. Clients can connect over Bluetooth Classic or by scanning a QR code on the same local Wi-Fi network or hotspot. Both routes share the three-client limit.
- Claude's [PR #5](https://github.com/rickevans86/Teleprompter/pull/5), [PR #6](https://github.com/rickevans86/Teleprompter/pull/6), [PR #8](https://github.com/rickevans86/Teleprompter/pull/8), and [PR #10](https://github.com/rickevans86/Teleprompter/pull/10) are merged in main. They fix Android SDK setup, add a startup update check, and add a signed release pipeline and in-app updater.
- The automated release version code is the workflow run number plus 2. The v1.1.7 release published the QR pairing change. Its Android build job succeeded, and its UI job could not access KVM.
- After Rick reported both connection methods failing on a phone and tablet, Codex updated bonding, Wi-Fi certificate selection, and failure messages. Rick’s screenshots of v1.1.8 showed failures before session setup. Codex added a Wi-Fi route retry, listener details, and Bluetooth discovery shutdown before RFCOMM. Rick’s v1.1.9 retest reached the Wi-Fi host but failed during TLS. The next patch uses a fresh TLS identity for each sharing session and retries a failed secure Bluetooth socket once. Physical retesting is pending.
- Authorized changes go directly to main. GitHub Issues track assignments and status, and [AGENTS.md](../AGENTS.md) records project commands and collaboration rules.

[Latest release](https://github.com/rickevans86/Teleprompter/releases/latest) · [QR release run](https://github.com/rickevans86/Teleprompter/actions/runs/46201767004)
