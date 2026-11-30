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
    ): ByteArray {
        val blob = ByteArray(pageSize * 3)
        "ANDROID!".toByteArray(Charsets.US_ASCII).copyInto(blob)
        ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(8, kernelSize)
            putInt(16, ramdiskSize)
            putInt(36, pageSize)
            putInt(40, headerVersion)
        }
        return blob
    }

    private fun invalid(data: ByteArray) {
        try {
            RecoveryImageInspector.inspect(ByteArrayInputStream(data))
            fail("Expected invalid recovery image")
        } catch (_: IllegalArgumentException) {
            // Invalid image is correctly rejected.
        }
    }

    @Test fun readsValidExperimentalImageWithoutClaimingItBoots() {
        val result = RecoveryImageInspector.inspect(ByteArrayInputStream(image()))
        assertEquals(12288L, result.sizeBytes)
        assertEquals(2L, result.headerVersion)
        assertEquals(4096L, result.pageSizeBytes)
        assertEquals(2300L, result.kernelSizeBytes)
        assertEquals(1400L, result.ramdiskSizeBytes)
        assertTrue(result.sha256.matches(Regex("[0-9a-f]{64}")))
    }

    @Test fun rejectsMissingBootMagic() {
        val data = image()
        data[0] = 0
        invalid(data)
    }

    @Test fun rejectsTruncatedImage() {
        invalid(image().copyOf(8192))
    }

    @Test fun rejectsEmptyRamdisk() {
        invalid(image(ramdiskSize = 0))
    }

    @Test fun rejectsUnsupportedHeader() {
        invalid(image(headerVersion = 4))
    }

    @Test fun checksumIsOnlyMatchingASeparatelySuppliedDigest() {
        val hash = RecoveryImageInspector.inspect(ByteArrayInputStream(image())).sha256
        assertTrue(RecoveryImageInspector.checksumMatches(hash, hash.uppercase()))
        assertFalse(RecoveryImageInspector.checksumMatches(hash, "0".repeat(64)))
        assertFalse(RecoveryImageInspector.checksumMatches(hash, "not a sha"))
    }
}
