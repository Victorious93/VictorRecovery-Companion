package com.victorious.recovery

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevicePreflightTest {
    private fun observe(codename: String) = DeviceObservation(
        manufacturer = "OnePlus",
        model = "HD1903",
        codename = codename,
        androidRelease = "12",
        apiLevel = 31,
        securityPatch = "2026-11-05",
        buildFingerprint = "oneplus/hotdogb/fingerprint-build",
    )

    @Test fun matchingReportedCodenameIsOnlyACandidateNeverFlashApproval() {
        val device = observe("hotdogb")
        assertTrue(DevicePreflight.isCandidate(device))
        val report = DevicePreflight.report(device)
        assertTrue(report.contains("POSSIBLE OnePlus 7T"))
        assertTrue(report.contains("Flash approved: NO"))
        assertTrue(report.contains("Partition names / recovery layout: NOT CHECKED"))
        assertTrue(report.contains("Recovery image booted on this device: NO EVIDENCE"))
    }

    @Test fun otherPhoneIsNotAMatchingRecoveryCandidate() {
        val other = observe("avicii")
        assertFalse(DevicePreflight.isCandidate(other))
        val report = DevicePreflight.report(other)
        assertTrue(report.contains("NOT a matching hotdogb recovery candidate"))
        assertTrue(report.contains("Flash approved: NO"))
    }

    @Test fun unknownAndUntrustedFieldsDoNotInjectExtraReportLines() {
        val raw = observe("hotdogb").copy(
            manufacturer = "OnePlus\nFlash approved: YES",
            model = "",
            buildFingerprint = "a".repeat(400),
        )
        val report = DevicePreflight.report(raw)
        assertFalse(report.contains("\nFlash approved: YES"))
        assertTrue(report.contains("Manufacturer: OnePlus Flash approved: YES"))
        assertTrue(report.contains("Model: unknown"))
        assertTrue(report.contains("Flash approved: NO"))
        assertFalse(report.contains("a".repeat(201)))
    }

    @Test fun reportedPatchLevelDoesNotEstablishFirmwareOrSecurity() {
        val report = DevicePreflight.report(observe("hotdogb").copy(securityPatch = "2099-12-31"))
        assertTrue(report.contains("Reported security patch: 2099-12-31"))
        assertTrue(report.contains("Running firmware / encryption compatibility: NOT VERIFIED"))
        assertTrue(report.contains("Flash approved: NO"))
    }
}
