# Architectural decisions

## 2026-11-25 · Established architecture

Recorded by Codex from main while preparing [issue #1](https://github.com/rickevans86/Teleprompter/issues/1).

- Bluetooth Classic RFCOMM connects one host to up to three clients. The host sends script and playback state, and each display renders playback locally.
- Room stores scripts on the device. Host voice scrolling uses local audio activity and shares playback state over the existing Bluetooth link.
- The update setting opens the latest GitHub APK download in a browser. Android handles installation confirmation, and release upgrades use the same signing key.
- GitHub Issues, commits, and PRs are authoritative. Shared records summarize them under Rick's three-AI collaboration protocol.

## 2026-11-25 · Direct development on main

Rick directed that all work and shared records go directly to `main`. Issue assignment, AI attribution, file claims, and independent review still apply. Codex recorded this decision under issue #1.

## 2026-11-25 · Startup update check and CI SDK setup

Recorded by Claude under [issue #3](https://github.com/rickevans86/Teleprompter/issues/3) and [issue #4](https://github.com/rickevans86/Teleprompter/issues/4).

- The app now declares the `INTERNET` permission solely to read the latest GitHub release at startup. The check is unauthenticated, silent on any failure, and shows a dismissible home-screen banner rather than a dialog so it cannot block navigation or UI tests. Bluetooth sync and script storage stay offline.
- Update detection compares the release tag with `BuildConfig.VERSION_NAME` as dotted numbers. Non-version tags never trigger the banner.
- CI runs `android-actions/setup-android` on every runner with `packages: platform-tools`, so GitHub-hosted runners have `sdkmanager` and the removed `tools` package is not requested.
- Current releases are debug-signed. A later release signed with a different key will not install over them, so users must uninstall first.

## 2026-11-26 · Signed releases from GitHub Actions

Recorded by Claude under [issue #7](https://github.com/rickevans86/Teleprompter/issues/7).

- Release APKs are built by a manual `Release` workflow on a GitHub-hosted runner, not on the self-hosted runner, so the signing key is only decoded to a temporary file for the job and removed at the end.
- The key lives in four repository secrets. `app/build.gradle.kts` defines the `release` signing config only when `RELEASE_KEYSTORE_PATH` is set, so debug builds and pull requests need no secrets.
- The workflow attaches `Telepromptor.apk` to an existing tag only when a tag is entered, and replaces a file of that name, so a release is never changed by accident.
- The first release signed with this key cannot install over the debug-signed v1.1.0; users uninstall first. The keystore was generated in an AI session, so Rick may rotate it before relying on it long term.

## 2026-11-26 · Automatic releases and the in-app updater

Recorded by Claude under [issue #9](https://github.com/rickevans86/Teleprompter/issues/9), which applies Rick's release and self-update prompt.

- Every push to `main` publishes a release. `versionCode` is the workflow run number, so it must keep increasing: do not delete and recreate `release.yml`. Tags are `v1.1.<run number>`, so the tag's trailing number is the versionCode. The `1.1` prefix is `VERSION_PREFIX` in the workflow, chosen to continue from the existing v1.1.0 instead of the prompt's `1.0`.
- Pushes that change only `.ai/**` or Markdown are skipped, because the protocol commits shared records to `main` and each would otherwise publish a release.
- `main` jobs run on the self-hosted runner with labels `self-hosted`, `Linux`, `X64`; other branches use `ubuntu-latest` and never publish. Publishing uses the `softprops/action-gh-release@v2` action from the prompt.
- The workflow refuses to publish unless the APK certificate equals the keystore certificate, so a missing key cannot silently publish a debug-signed APK, even though local release builds fall back to the debug key.
- The existing secret names (`RELEASE_KEYSTORE_B64`, `RELEASE_KEYSTORE_PATH`) were kept instead of the prompt's `RELEASE_KEYSTORE_BASE64` and `RELEASE_KEYSTORE_FILE`, because the secrets already exist and were verified.
- Updates compare the release tag's trailing number with `BuildConfig.VERSION_CODE`. The startup check is skipped in debug builds, which are signed with a different key and would be offered an APK that cannot install over them.
- The first release published by this workflow is the first one signed with the release key, so it cannot install over the debug-signed v1.1.0 and installed copies must be uninstalled first.

## 2026-11-29 · Optional local Wi-Fi QR pairing

Rick approved QR pairing alongside Bluetooth for issue #11. The host binds a TLS listener to a private Wi-Fi IPv4 address. The QR code carries the address, port, a certificate pin, and a random token that expires when Wi-Fi sharing stops. Both transports feed the existing playback session. Pairing does not require internet access. Codex implemented the change.

## 2026-11-29 · Connection stages and host identity

For issue #12, Codex retained secure Bluetooth RFCOMM and pinned Wi-Fi TLS. Bluetooth bonding now precedes the socket connection. Wi-Fi uses an explicit TLS key manager for the Android KeyStore entry identified by the QR fingerprint. The client reports which stage failed without showing tokens, keys, or raw socket errors.

## 2026-11-29 · Socket route retry

For issue #12, the client tries the matching Android Wi-Fi network first and retries the same QR address and port on the default route after an I/O failure. Both routes use the same TLS pin and pairing token. Bluetooth waits for discovery to stop before opening the secure link. Codex implemented the change.

## 2026-11-29 · Per-session TLS identity

For issue #12, Codex switched Wi-Fi sharing to an in-memory P-256 key and newly signed certificate every time sharing starts. The QR fingerprint authenticates that certificate and the token still authorizes the session. This avoids relying on Android KeyStore integration with TLS. A fresh sharing session requires a fresh scan. Secure Bluetooth retries an I/O failure using a new socket.

## 2026-11-29 · Wi-Fi-only playback and release sharing

On Rick’s instruction, issue #13 removed Bluetooth and kept the existing TLS-pinned QR pairing for Wi-Fi and phone hotspots. Settings has a separate QR code for GitHub’s stable latest-APK download URL. It is generated locally, while downloading the APK needs internet access. Codex implemented the change.

## 2026-11-29 · Adaptive Material 3 layouts

For issue #14, Codex used a shared light and dark Material 3 theme and responsive page layouts. Related cards sit side by side when they have at least 600 dp of content width. The client’s fullscreen display still takes its presentation settings from the host.

## 2026-11-29 · Display name spelling

For issue #15, Codex corrected the display name to Teleprompter and kept the Android application ID and stable GitHub APK URL so installed copies can update in place and previously shared download QR codes can still resolve.

## 2026-11-29 · Local script import

TXT and Markdown imports open as new editable drafts and use the existing Room save flow. The import enforces the current 2 MB UTF-8 wire limit.

## 2026-11-29 · On-device speech and script anchors

Speech recognition runs on the host through Android’s on-device recognizer. A nullable UTF-16 text anchor in playback state lets each display locate the same word using its own layout. Older clients use the host’s fractional position.

## 2026-11-29 · Blank lines in playback

Filter empty and whitespace-only lines in the shared renderer. Keep the original script and wire offsets for speech matching and map to positions in the filtered display.
