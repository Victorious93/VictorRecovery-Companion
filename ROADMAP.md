# Roadmap — VictorRecovery Companion

The README lists recovery installation, backup scheduling, flash lists and backup browsing as planned. This file
orders that work. Every phase after R1 needs the owner's go-ahead before code starts, because it moves the app from
read-only towards changing the phone.

## R0 — Done (in source, CI green)

- [x] Read-only boot/recovery image inspector (header v0–v2, DTBO/DTB, SHA-256, checksum compare)
- [x] Read-only device preflight with manual sharing

## R1 — Read-only polish (safe to do now)

- [ ] Run the debug APK on a real phone and record what works in a device-test note.
- [ ] Keep the inspection result across rotation (move it into a `ViewModel` or saved state).
- [ ] Recognise boot header v3/v4 and `vendor_boot` images. Today they are refused as unsupported, which is safe but
      blocks most Android 11+ devices.
- [ ] Replace the deprecated `startActivityForResult` with the Activity Result API.

## R2 — Backup browsing (read-only, needs owner OK)

- [ ] Read a VictorRecovery backup folder the owner picks (Storage Access Framework) and list its images with sizes
      and checksums. No restore.

## R3 — Flash list (planning only, needs owner OK)

- [ ] Let the owner build an ordered list of images to flash **in VictorRecovery**, exported as a file. The companion
      itself still flashes nothing.

## R4 — Anything that writes to the phone

Not planned until the owner asks. It would need root or an unlocked-bootloader workflow, a written threat model, a
tested rollback, and the owner's explicit approval for each step.

---
*Victorious Framework*
