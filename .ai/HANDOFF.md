# Handoff

**Agent** — Codex

**Completed** — Added an optional English Follow words mode driven by Android’s on-device speech recognizer. Clients render the same script offset at their own line wrapping.

**In progress** — Independent review. Test matching, pause and repeat behavior, and alignment with a phone and tablet using the signed release.

**Branch/commit** — `main`. See [issue #17](https://github.com/rickevans86/Teleprompter/issues/17) for the implementation commit.

**Tests** — Both debug APKs assembled. All 38 JVM tests, ktlint, and detekt passed. Android UI and live on-device speech tests: Not run because no compatible phone or working emulator was available. The import commit’s CI UI job stopped at the runner’s /dev/kvm check.

**Blockers** — Rick has yet to name an independent reviewer.

**Next action** — Test matching, pause and repeat behavior, and alignment with a phone and tablet using the signed release.

**Shared records updated** — Yes

**Remote synchronization** — Confirmed with main at `c577d0d` before committing.
