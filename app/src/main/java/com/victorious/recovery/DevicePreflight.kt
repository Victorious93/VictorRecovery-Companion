package com.victorious.recovery

import java.util.Locale

/** Unprivileged Android-reported attributes; neither trusted identity nor a flashing decision. */
data class DeviceObservation(
    val manufacturer: String,
    val model: String,
    val codename: String,
    val androidRelease: String,
    val apiLevel: Int,
    val securityPatch: String,
    val buildFingerprint: String,
)

/** Display-only preparation for a separate owner-approved physical recovery test. */
object DevicePreflight {
    const val FIRST_RECOVERY_TARGET = "hotdogb"

    fun isCandidate(device: DeviceObservation): Boolean =
        device.codename.trim().lowercase(Locale.ROOT) == FIRST_RECOVERY_TARGET

    fun report(device: DeviceObservation): String {
        val assessment = if (isCandidate(device)) {
            "POSSIBLE OnePlus 7T (hotdogb) recovery candidate — NOT VERIFIED"
        } else {
            "NOT a matching hotdogb recovery candidate"
        }
        return listOf(
            "VictorRecovery read-only device preflight",
            "Assessment: " + assessment,
            "Manufacturer: " + safe(device.manufacturer),
            "Model: " + safe(device.model),
            "Reported codename: " + safe(device.codename),
            "Android release: " + safe(device.androidRelease) + " (API " + device.apiLevel + ")",
            "Reported security patch: " + safe(device.securityPatch),
            "Reported build fingerprint: " + safe(device.buildFingerprint, 200),
            "Bootloader lock state: NOT CHECKED",
            "Partition names / recovery layout: NOT CHECKED",
            "Running firmware / encryption compatibility: NOT VERIFIED",
            "Backup images and restore procedure: NOT VERIFIED",
            "Recovery image booted on this device: NO EVIDENCE",
            "Flash approved: NO",
            "This is software-reported data and can be spoofed; verify independently via",
            "authorized ADB/fastboot and a known-good recovery procedure before flashing.",
        ).joinToString("\n")
    }

    private fun safe(raw: String, max: Int = 100): String =
        raw.trim()
            .map { if (it.code < 32 || it.code == 127) ' ' else it }
            .joinToString("")
            .take(max)
            .ifBlank { "unknown" }
}
