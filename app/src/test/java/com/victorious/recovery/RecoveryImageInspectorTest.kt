package com.victorious.recovery

import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RecoveryImageInspectorTest {
    private fun image(
        kernelSize: Int = 2300,
        ramdiskSize: Int = 1400,
        headerVersion: Int = 2,
        pageSize: Int = 4096,
        recoveryDtboSize: Int = 900,
        dtbSize: Int = 500,
    ): ByteArray {
        val aligned: (Int) -> Int = { ((it + pageSize - 1) / pageSize) * pageSize }
        val legacyEnd = pageSize + aligned(kernelSize) + aligned(ramdiskSize)
        val dtbo = if (headerVersion >= 1) aligned(recoveryDtboSize) else 0
        val dtb = if (headerVersion == 2) aligned(dtbSize) else 0
        val blob = ByteArray(legacyEnd + dtbo + dtb)
        "ANDROID!".toByteArray(Charsets.US_ASCII).copyInto(blob)
        ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(8, kernelSize)
            putInt(16, ramdiskSize)
            putInt(36, pageSize)
            putInt(40, headerVersion)
            if (headerVersion >= 1) {
                putInt(1632, recoveryDtboSize)
                putLong(1636, if (recoveryDtboSize == 0) 0 else legacyEnd.toLong())
                putInt(1644, if (headerVersion == 1) 1648 else 1660)
            }
            if (headerVersion == 2) putInt(1648, dtbSize)
        }
        return blob
    }

    private fun invalid(data: ByteArray) {
        try {
            RecoveryImageInspector.inspect(ByteArrayInputStream(data))
            fail("Expected invalid recovery image")
        } catch (_: IllegalArgumentException) {
            // The inspector correctly refused a malformed image.
        }
    }

    @Test fun readsAllV2SectionsWithoutClaimingImageIsFlashReady() {
        val result = RecoveryImageInspector.inspect(ByteArrayInputStream(image()))
        assertEquals(20480L, result.sizeBytes)
        assertEquals(2L, result.headerVersion)
        assertEquals(4096L, result.pageSizeBytes)
        assertEquals(2300L, result.kernelSizeBytes)
        assertEquals(1400L, result.ramdiskSizeBytes)
        assertEquals(900L, result.recoveryDtboSizeBytes)
        assertEquals(500L, result.deviceTreeSizeBytes)
        assertEquals(20480L, result.minimumDeclaredSizeBytes)
        assertTrue(result.sha256.matches(Regex("[0-9a-f]{64}")))
    }

    @Test fun acceptsLegacyVersionZeroAndOneSections() {
        for (version in 0..1) {
            val result = RecoveryImageInspector.inspect(ByteArrayInputStream(image(headerVersion = version)))
            assertEquals(version.toLong(), result.headerVersion)
            assertEquals(0L, result.deviceTreeSizeBytes)
        }
    }

    @Test fun rejectsMissingBootMagic() {
        val data = image()
        data[0] = 0
        invalid(data)
    }

    @Test fun rejectsTruncatedRamdisk() {
        invalid(image(headerVersion = 0).copyOf(8192))
    }

    @Test fun rejectsTruncatedDtboEvenWhenKernelAndRamdiskArePresent() {
        val data = image(headerVersion = 1)
        invalid(data.copyOf(data.size - 4096))
    }

    @Test fun rejectsTruncatedV2Dtb() {
        val data = image()
        invalid(data.copyOf(data.size - 4096))
    }

    @Test fun rejectsMissingV2DeviceTree() {
        invalid(image(dtbSize = 0))
    }

    @Test fun rejectsOverlappingRecoveryDtboOffset() {
        val data = image()
        ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).putLong(1636, 4096)
        invalid(data)
    }

    @Test fun rejectsUnalignedRecoveryDtboOffset() {
        val data = image()
        ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).putLong(1636, 12289)
        invalid(data)
    }

    @Test fun rejectsInvalidDeclaredHeaderSize() {
        val data = image()
        ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).putInt(1644, 1648)
        invalid(data)
    }

    @Test fun rejectsUnsupportedHeader() {
        invalid(image(headerVersion = 4))
    }

    @Test fun rejectsEmptyRamdisk() {
        invalid(image(ramdiskSize = 0))
    }

    @Test fun checksumIsOnlyMatchingASeparatelySuppliedDigest() {
        val hash = RecoveryImageInspector.inspect(ByteArrayInputStream(image())).sha256
        assertTrue(RecoveryImageInspector.checksumMatches(hash, hash.uppercase()))
        assertFalse(RecoveryImageInspector.checksumMatches(hash, "0".repeat(64)))
        assertFalse(RecoveryImageInspector.checksumMatches(hash, "not a sha"))
    }
}
