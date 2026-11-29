# Teleprompter

A native Android teleprompter. One phone controls playback and up to three Android displays follow over local Wi-Fi or a phone hotspot. Teleprompting works offline and requires no app account or remote storage.

## Build and run

Use Android Studio, a JDK 17 or later, and the Android 17 SDK (API 37). The app supports Android 8.0 and later. Open this repository as a Gradle project or run:

```sh
sdkmanager 'platforms;android-37.0' 'build-tools;36.0.0'
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Run Compose instrumentation tests with `./gradlew :app:connectedDebugAndroidTest` on an emulator or connected device. GitHub Actions builds the APK, runs the JVM and emulator suites, and uploads the debug APK. Run `./gradlew ktlintCheck detekt` for style and static analysis.

## Install and update

Download `Telepromptor.apk` from the [latest release](https://github.com/rickevans86/Teleprompter/releases/latest) and install it. The first time, Android asks you to allow installs from your browser or file manager.

The QR code in **Settings** opens the latest APK download on a second device. This download needs internet access.

After that the app updates itself. Open **Settings → Check for updates**. Teleprompter looks up the latest GitHub release, and if it is newer than the installed build the button changes to **Update ready — tap to install**. Tapping it downloads the APK and opens the Android installer. The first time, Android asks you to allow Teleprompter to install apps. Allow it, come back to the app, and tap **Continue installing**. Updates between signed releases keep your local scripts.

When the app starts it runs the same check quietly and shows an **Update available** banner on the home screen if a newer release exists. **Install** continues the flow above and **Later** dismisses the banner. The check stays silent when the phone is offline or GitHub cannot be reached, and debug builds skip the startup check. QR pairing uses only the local network. Teleprompting itself works offline.

Earlier debug builds use a separate signing key. Save a copy of each script before removing a debug build to install the signed release.

## Releases

Every push to `main` builds a signed APK and publishes it, so there is nothing to bump or upload by hand.

- **Pipeline:** `.github/workflows/release.yml` runs on the self-hosted runner for `main`, builds `:app:assembleRelease` and signs it with the release key. Pushes that only change `.ai/**` or Markdown files are skipped.
- **Version:** `versionCode` is the workflow run number plus 2 and `versionName` is `v1.1.<versionCode>`. The release tag is the same `v1.1.<versionCode>`, and the app reads the number at the end of the tag to decide whether a release is newer. To start a new `1.x` line, change `VERSION_PREFIX` in the workflow. The run number must keep increasing, so do not delete and recreate the workflow file.
- **Checks before publishing:** the run compares the APK's certificate with the release keystore, checks the `versionCode`, and only then publishes `Telepromptor.apk` with generated release notes. Branch runs and manual runs from other branches run the same checks but never publish.
- **Secrets:** the workflow needs four repository secrets: `RELEASE_KEYSTORE_B64` (the keystore, base64 encoded), `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD`. It stops early and names any that are missing. Keep a separate backup of the keystore and its passwords, because without them installed copies cannot be updated. The keystore is never committed (`*.jks`, `*.keystore` and `*.apk` are ignored).
- **Local builds:** without the secrets a release build is signed with the debug key and `versionName` is `0.0.1-dev`. Set `RELEASE_KEYSTORE_PATH` and the three other variables to sign locally.
- **First signed release:** it cannot install over a debug-signed build, so remove the old app first.

## CI runner

Pushes to `main` and `native-teleprompter` use a repository runner with the standard `self-hosted`, `Linux`, and `X64` labels. Pull requests and pushes to other branches use GitHub-hosted runners. Keep write access to the self-hosted branches limited to people you trust with the runner machine.

The runner needs a supported version of the GitHub Actions runner software and access to GitHub, Maven and Android SDK downloads. The UI job uses an x86_64 emulator and requires hardware virtualization with read and write access to `/dev/kvm` for the runner account. The APK build and JVM tests can run without KVM.

## Pair by Wi-Fi QR code

1. Connect both devices to the same Wi-Fi network or hotspot. Internet service is optional.
2. On the host, choose **HOST**, open a script, tap **Go live**, then **Clients → Show Wi-Fi QR code**.
3. On the other device, choose **CLIENT → Scan Wi-Fi QR code** and point its camera at the host screen. Allow camera access and, on Android 17+, local network access when prompted.
4. Return to the host controls and tap **Play**. Up to three clients can join the session.

The QR code authorizes access to the current Wi-Fi sharing session and verifies its unique certificate. Restarting sharing creates a fresh certificate and QR code. Keep it private and tap **Stop Wi-Fi sharing** when finished. If guest Wi-Fi blocks communication between phones, try the host phone’s hotspot. Wi-Fi QR pairing uses a private IPv4 address, so IPv6-only networks are unsupported. Rescan if the host changes network or restarts Wi-Fi sharing.

### If a client cannot connect

- For Wi-Fi, keep **Show Wi-Fi QR code** active on the host and scan the current code. Compare the host’s **Wi-Fi listening at** address with the address in the tablet’s connection message. If there is no reply, turn on a hotspot on the host phone, connect the tablet to it, restart Wi-Fi sharing in Teleprompter, and scan the new code.
- The client shows whether the failure happened while opening the link, securing the Wi-Fi connection, or starting the Teleprompter session.

## Import scripts

In **Host → Script editor**, tap **Import script** and choose a TXT or Markdown file. You can also send text or a supported file to Teleprompter from another app’s **Share** menu. The editor opens a new editable draft and asks before replacing the current draft. Tap **Save** to add it to your library. Markdown is imported as editable source text. The reading-time estimate uses 150 words per minute.

## Voice scrolling

In the host’s live panel, tap **Start voice scrolling** and grant microphone access. The script moves at the selected speed while you speak and pauses after about half a second of quiet. Connected clients follow the same playback. Tap **Stop voice** to pause and turn off the microphone. Use **Play** or **Restart** for manual playback and its optional countdown.

Voice scrolling listens only while the host’s live panel is in the foreground. It stops when you leave the panel or lock the phone. The microphone audio is processed on the host and is never saved or sent to clients. The detector reacts to sound level and sustained background noise can trigger it. It works best close to the host microphone in a quiet room.

### Follow words

On a supported Android 12 or newer host, tap **Follow words** in the live panel. This mode uses Android’s on-device English (US) recognizer. It waits for a matching phrase, follows confidently matched repeats or skips, and ignores bracketed stage directions. Each updated client puts the matched word’s line at its own reading guide. Older clients use the host’s approximate scroll position.

On-device recognition and the English model depend on the phone’s speech service. If the feature is unavailable, use **Start voice scrolling** or **Play**. Recognition runs on the host while the live panel is visible. Neither microphone audio nor transcripts are sent to clients. Tap **Stop voice** or drag the position slider to leave Follow words mode.

## Android permissions

- **Camera** is requested when scanning a pairing QR code. **Local network** access on Android 17+ is requested when choosing Wi-Fi pairing.
- **Microphone** is requested only when you start voice scrolling. Manual playback works without it.
- The Wi-Fi host uses a connected-device foreground service and holds a partial wake lock while at least one client is connected so playback sync can continue with its screen off. Android may show its notification in the active apps panel depending on notification settings.

## Playback behavior and limitations

The host preview and client reading display skip blank and whitespace-only lines. The editor and saved scripts keep the original line breaks. Use the same app version on the host and clients so their playback spacing matches.

Positions are fractions of measured text height. The host derives the fractional playback rate from its preview, so devices stay close in overall progress even though line wrapping, speed in physical pixels, and the visible line can differ. An intentional seek or a fresh connection resynchronizes immediately. During playback, small drift is ignored.

A disconnected client continues its last playback state until reconnection or until it reaches the end. Client reconnection lasts while the client screen is active. The host service survives the screen turning off, but a force-stop or process termination ends the session. Room preserves explicitly saved scripts; the live session and unsaved drafts are in memory. Scripts are limited to 2 MB of UTF-8, and titles to 200 characters.
