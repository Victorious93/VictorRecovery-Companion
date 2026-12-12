# Architecture — VictorRecovery Companion

Single `:app` module, Kotlin, Android views. Three source files.

```
app/src/main/java/com/victorious/recovery/
  MainActivity.kt            UI: preflight text + share button, image picker, checksum compare
  DevicePreflight.kt         DeviceObservation (Build.* values) -> plain-text report
  RecoveryImageInspector.kt  streaming boot-image parser + SHA-256
app/src/test/java/com/victorious/recovery/
  DevicePreflightTest.kt
  RecoveryImageInspectorTest.kt
```

## Flows

**Device preflight.** `MainActivity.onCreate` fills a `DeviceObservation` from `android.os.Build` and passes it to
`DevicePreflight.report`. The report strips control characters, caps field length, marks the device as a *possible*
`hotdogb` candidate or not, and lists every check it did **not** do (bootloader state, partitions, firmware
compatibility, backups). The Share button sends the text through `Intent.ACTION_SEND`; nothing is sent otherwise.

**Image inspection.** The owner picks a file with `ACTION_OPEN_DOCUMENT`. A background thread opens the stream and
calls `RecoveryImageInspector.inspect`:

1. Reads the first 48 bytes, checks the `ANDROID!` magic, header version 0–2, a valid page size and non-empty
   kernel and ramdisk.
2. Reads the rest of the first page (holds the whole v1/v2 header). For v1/v2 it checks the declared header size
   and the recovery DTBO offset; for v2 it requires a DTB.
3. Hashes the whole file in 64 KiB chunks, refuses anything over 1 GiB, and refuses a file shorter than the
   sections its header declares.

The result (sizes, header version, SHA-256) is shown on screen. `checksumMatches` compares it with a 64-hex-digit
checksum the owner types in.

## Boundaries

- No `INTERNET` permission, `allowBackup="false"`, one exported component (the launcher activity).
- No root, no Shizuku, no fastboot or ADB. The app cannot see partitions or the bootloader lock state, which is why
  the report says those are not checked.
- The inspection result lives in an activity field, so it is lost when the activity is recreated (rotation).

## Signing

Debug builds in CI use this project's own fixed debug keystore, decoded from Actions secrets at build time. Local
builds without those variables use the default Android debug key, so a local APK will not install over a CI APK.

---
*Victorious Framework*
