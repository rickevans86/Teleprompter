# AI activity log

## 2026-11-25 · Codex · Issue #1

- Inspected main, Issues, and open PRs. Found no shared coordination records or overlapping PRs.
- Created the six AI and status labels, opened and claimed issue #1, and prepared AGENTS.md and the six shared records.
- Ran eight JVM tests successfully. The UI test APK assembly, ktlint, and detekt checks succeeded using up-to-date outputs. UI tests were not run because this workspace has no connected Android device or hardware-enabled emulator.
- Submitted the setup changes for Rick to assign an independent reviewer. The branch is `codex/1-collaboration-protocol`.

[Issue #1](https://github.com/rickevans86/Teleprompter/issues/1)

## 2026-11-25 · Codex · Issue #1

- Applied Rick’s direct-to-main instruction to the repository protocol and updated the shared records. Preserved the setup history from PR #2.
- Rebuilt the task board from current GitHub Issues. Android tests were not rerun for these documentation changes.

## 2026-11-25 · Claude · Issues #3 and #4

- Diagnosed the failing Android CI from job logs. The self-hosted runner lacked `unzip` (fixed by Rick) and `setup-android` then failed requesting the removed `tools` package. GitHub-hosted runners had no `sdkmanager` because `setup-android` only ran on self-hosted runners.
- Issue #3: ran `setup-android` on every runner with `packages: platform-tools` (commit `4b5665f` on `claude/3-ci-sdk-setup`). The branch build and UI tests passed on re-run. The first attempt failed resolving the Kotlin Compose plugin and passed unchanged on retry, which suggests a transient network error.
- Issue #4: added a startup update check (commit `df79803` on `claude/4-startup-update-check`, stacked on #3). CI run 45613979770 passed: `build` (assembleDebug, unit tests including the new `UpdateCheckerTest`, androidTest assembly) and `ui-tests` (emulator).
- Rick attached the CI debug APK to the v1.1.0 draft as `Telepromptor.apk` and published it. Claude could not download the artifact from its sandbox and did not attach or publish the release.
- ktlint and detekt: Not run. This workspace has no Android SDK, and CI does not run them. No other agent's work overlapped.

[Issue #3](https://github.com/rickevans86/Teleprompter/issues/3) · [Issue #4](https://github.com/rickevans86/Teleprompter/issues/4)

## 2026-11-26 · Claude · Issue #7

- Rick asked Claude to generate the release keystore. Claude generated a PKCS12 keystore in its sandbox, sent it to Rick as files, and securely deleted its copies. Claude cannot write repository secrets (the Actions secrets API is blocked for its session), so Rick added `RELEASE_KEYSTORE_B64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD` himself. The key and passwords passed through the chat.
- Added `.github/workflows/release.yml` and an env-driven release signing config in `app/build.gradle.kts` (branch `claude/7-signed-release`, stacked on #3 and #4).
- Verified with a branch run (Release run 45715101100): it succeeded, `apksigner` verified the APK, and its certificate SHA-256 `02c07fb525ec627739518433aafeb45b8b23392ab6f3f902962be04b7cfe625e` matches the generated keystore. The release-attach step was skipped (no tag given), so attaching to a release is Not run. A temporary push trigger used for this was removed afterwards, so `workflow_dispatch` can only be run once the workflow is on `main`.
- No release was published or changed by Claude in this issue. v1.1.0 still carries the debug-signed APK.

[Issue #7](https://github.com/rickevans86/Teleprompter/issues/7)

## 2026-11-26 · Claude · Issue #9

- Rick asked Claude to apply his "Android Release & Self-Update Setup" prompt to this repo. Much of it already existed on Claude's open branches, so Claude kept the existing secrets and signing config (`RELEASE_KEYSTORE_B64`, `RELEASE_KEYSTORE_PATH`, and so on, already set) and replaced the manual release workflow (#7) and the version-name update check (#4) with the prompt's design (branch `claude/9-release-updater`, stacked on #3, #4 and #7).
- Build: `versionCode` and `versionName` come from `-PversionCode` and `-PversionName` with local defaults 1 and `0.0.1-dev`; a local release build falls back to the debug key. `release.yml` now runs on every push to `main` (skipping `.ai/**` and Markdown), builds on the self-hosted runner, and publishes `Telepromptor.apk` under `v1.1.<run number>`. Before publishing it checks that the APK certificate equals the keystore certificate and that the APK `versionCode` matches.
- App: Settings has "Check for updates" with check, ready, permission, download and install states (`UpdateFlow`), a FileProvider and the install permission. The tag's trailing number is compared with `BuildConfig.VERSION_CODE`. The startup banner shares the same state and is skipped in debug builds. The old version-name comparison was removed.
- Verified with branch runs (Release APK run 45758170297, Android run 45758170240): ktlint and detekt passed on the whole project after Claude fixed four detekt findings in its own code, both Android jobs (build, unit tests, emulator UI tests) passed, the APK certificate SHA-256 `02c07fb525ec627739518433aafeb45b8b23392ab6f3f902962be04b7cfe625e` matched the keystore, and `versionCode` 3 and `versionName` v1.1.3 matched. The publish step was skipped on the branch, and the only release is still v1.1.0. A temporary branch trigger and style step used for this were removed afterwards.
- Not run: publishing a release (only possible from `main`), the first run of this workflow on the self-hosted runner, and installing an update on a phone. The existing UI test was changed from "Update app" to "Check for updates".
- Rebuilt the task board from current GitHub Issues; it had listed #3, #4 and #7 as in-progress after they moved to review.

[Issue #9](https://github.com/rickevans86/Teleprompter/issues/9)

## 2026-11-29 · Codex · Issues #3, #4, #7, #9, and #11

- Integrated the stacked Claude-authored PRs #5, #6, #8, and #10 into main in a single fast-forward. The Android build, JVM tests, and lint checks passed locally.
- Adjusted automated release version codes to exceed the earlier APK and protected the temporary keystore file with restrictive permissions in commit `9512f2d`.
- Implemented optional local Wi-Fi QR pairing for issue #11. Built the debug APK and instrumentation APK, passed 25 JVM tests, and passed ktlint and detekt. Android instrumentation and physical two-phone pairing were not run because there was no connected Android device or hardware-enabled emulator.

## 2026-11-29 · Codex · Issue #12

- Added Bluetooth bonding before opening RFCOMM, explicit Wi-Fi host key selection, and connection messages for link, TLS, and session failures.
- Fixed handling of a disconnect before HELLO and verified the host's fourth-client refusal in the existing protocol test.
- Built both APKs and passed 25 JVM tests, ktlint, and detekt. A local JDK TLS loopback accepted the correct pin and rejected a mismatch. Android instrumentation and physical pairing were not run because no suitable Android device or emulator was available.

## 2026-11-29 · Codex · Issue #12 follow-up

- Rick’s screenshots showed failures before Wi-Fi TLS or the Bluetooth session handshake. Added a Wi-Fi route retry, host listener details, and Bluetooth discovery shutdown before opening RFCOMM.
- Built the debug and instrumentation APKs. All 28 JVM tests, ktlint, and detekt passed. Android instrumentation and a physical two-device retest were not run because no Android device or hardware-enabled emulator was available.

## 2026-11-29 · Codex · Issue #12 TLS follow-up

- Rick’s Wi-Fi screenshot showed the TCP connection had succeeded and the TLS handshake failed. Replaced the Android KeyStore TLS identity with a new in-memory P-256 identity for each sharing session and kept QR pin verification.
- Added one retry with a fresh secure RFCOMM socket after a Bluetooth I/O failure.
- Built both APKs. All 30 JVM tests, ktlint, and detekt passed. TLS 1.2 and TLS 1.3 loopbacks also passed using desktop Conscrypt. Android instrumentation and physical two-device testing were not run.

## 2026-11-29 · Codex · Issue #13

- Rick confirmed phone-hotspot Wi-Fi worked and requested Wi-Fi-only sessions. Removed the Bluetooth implementation, screens and permissions and preserved pinned Wi-Fi pairing.
- Created a mint-and-navy teleprompter logo for the Android launcher and home screen. Added a Settings download QR using the stable latest-APK URL.
- Built both APKs. All 31 JVM tests, ktlint, and detekt passed. Decoded the generated download QR and confirmed the APK URL returned HTTP 200. Android instrumentation and a physical retest of this build were not run.

## 2026-11-29 · Codex · Issue #14

- Applied a Material 3 light and dark theme based on the app logo. Refreshed the home, editor, host preview and controls, Wi-Fi pairing, and Settings. Added layouts that stack on phones and place related cards side by side on wider screens.
- Updated home navigation and playback UI tests for scrollable layouts. Both debug APKs assembled and all 31 JVM tests, ktlint, and detekt passed. Android UI tests and visual verification were not run because the emulator could not start within the workspace disk limit.

## 2026-11-29 · Codex · Issue #15

- Corrected the app name to Teleprompter in the Android launcher label, Home, Settings, Wi-Fi pairing, host notifications, and the release title. Updated documentation and UI test expectations.
- Built the debug and Android test APKs. All 31 JVM tests, ktlint, and detekt passed. APK metadata confirms the corrected label and the existing Android application ID. Android UI tests were not run because no Android device or working emulator was available.

## 2026-11-29 · Codex · Issue #16

- Added local TXT and Markdown import from Files and Android Share, draft replacement confirmation, and a word count and reading-time estimate.
- Debug and Android test APKs built. All 34 JVM tests and detekt passed. Android UI tests: Not run because no Android device or working emulator was available.

## 2026-11-29 · Codex · Issue #17

- Added an optional English Follow words mode driven by Android’s on-device speech recognizer. Clients render the same script offset at their own line wrapping.
- Both debug APKs assembled. All 38 JVM tests, ktlint, and detekt passed. Android UI and live on-device speech tests: Not run because no compatible phone or working emulator was available. The import commit’s CI UI job stopped at the runner’s /dev/kvm check.

## 2026-11-29 · Codex · Issue #18

- The host preview and clients skip empty and whitespace-only lines during playback. Original scripts keep their formatting, and Follow words maps source offsets to the displayed text.
- Both debug APKs assembled. All 41 JVM tests, ktlint, and detekt passed. Android UI and live speech: Not run because no compatible phone or working emulator was available.
