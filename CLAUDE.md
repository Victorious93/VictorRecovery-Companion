# CLAUDE.md — VictorRecovery Companion

Notes for AI coding agents working in this repository. Read [ARCHITECTURE.md](ARCHITECTURE.md) for the code map and
[ROADMAP.md](ROADMAP.md) for what to build next.

## What this app is

Android companion for [VictorRecovery](https://github.com/Victorious93/VictorRecovery). Package id
`com.victorious.recovery`, version `0.0.1-experimental`. Today it does two **read-only** things:

1. Inspects a boot/recovery image the owner picks (legacy boot header v0–v2, sizes, DTBO/DTB, SHA-256, optional
   comparison with an expected checksum).
2. Shows a device preflight report built from what Android says about the phone, which the owner can share through
   the system sharesheet.

It has **never been run on a phone**. CI is the only evidence that it builds.

## Hard rules

1. **Read-only until the owner says otherwise.** No partition writes, no `su`, no fastboot/ADB calls, no flashing,
   no backup jobs. Anything that could change a partition needs the owner's explicit go-ahead first, and a written
   design in ROADMAP.md before code.
2. **Never approve a flash.** The preflight report must keep saying `Flash approved: NO`. Build properties can be
   spoofed, so the app may only call a device a *possible* candidate. First target: OnePlus 7T, codename `hotdogb`.
3. **No uploads.** Nothing leaves the phone unless the owner shares it themselves. No analytics, no network
   permission (the manifest has none; keep it that way).
4. **Fleet ties stay optional.** The app must work alone. Do not add a bridge to droidcommand-AI without the owner
   asking.
5. Never commit a keystore or key password. CI signs debug builds from the `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
   `KEY_ALIAS` and `KEY_PASSWORD` Actions secrets. Release signing does not exist yet.
6. No releases, tags or deploys without the owner's say-so.

## Build and test

```sh
./gradlew testDebugUnitTest assembleDebug   # JDK 17, Android SDK 34
```

Unit tests live in `app/src/test/java/com/victorious/recovery/`. The two logic objects
(`RecoveryImageInspector`, `DevicePreflight`) are plain Kotlin: test new logic there, not in the activity.

## CI

`.github/workflows/build-debug.yml` runs the unit tests, builds the debug APK, prints the signer's SHA-256 and
uploads the APK as `victorrecovery-companion-debug-apk`.

## Style

Kotlin, views (not Compose), `minSdk 26`. Dark neon theme: `#0B0F1A`, `#00E5FF`, `#FF2BD6`. Keep user-facing
text plain and say clearly what is *not* checked.

---
*Victorious Framework*

## Standing documentation rule

Whenever you add a feature, add new code, or merge a PR that changes behavior in this repo, you MUST:

1. Update this repo's README to mirror the change, so a reader knows what the project does now.
2. Record the change for the Fleet Guide handbook (the offline fleet to-do manual maintained by the Fleet Guide bot), so the handbook stays current.

Shared fleet standard: [victorious-fleet CLAUDE.md](https://github.com/Victorious93/victorious-fleet/blob/main/CLAUDE.md) and [fleet-manifest ROADMAP.md](https://github.com/Victorious93/fleet-manifest/blob/main/ROADMAP.md).
