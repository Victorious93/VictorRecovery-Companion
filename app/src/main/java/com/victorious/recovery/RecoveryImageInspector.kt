package com.victorious.recovery

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/** Necessary structural checks for experimental Android boot/recovery images; never authorizes flashing. */
object RecoveryImageInspector {
    const val MAX_IMAGE_BYTES: Long = 1024L * 1024L * 1024L

    data class Result(
        val sizeBytes: Long,
        val sha256: String,
        val headerVersion: Long,
        val pageSizeBytes: Long,
        val kernelSizeBytes: Long,
        val ramdiskSizeBytes: Long,
    )

    /** Streaming inspection: at most 64 KiB of image data in memory. The caller owns [stream]. */
    fun inspect(stream: InputStream): Result {
        val digest = MessageDigest.getInstance("SHA-256")
        val header = ByteArray(48)
        var offset = 0
        while (offset < header.size) {
            val n = stream.read(header, offset, header.size - offset)
            require(n > 0) { "File too small for Android boot header" }
            offset += n
        }
        require(header.copyOfRange(0, 8).contentEquals("ANDROID!".toByteArray(Charsets.US_ASCII))) {
            "Not an Android boot image"
        }
        val page = u32(header, 36)
        val version = u32(header, 40)
        val kernel = u32(header, 8)
        val ramdisk = u32(header, 16)
        val second = u32(header, 24)
        require(version in 0..2) { "Unsupported boot image header version" }
        require(page in listOf(2048L, 4096L, 8192L, 16384L)) { "Invalid page size" }
        require(kernel > 0 && ramdisk > 0) { "Empty kernel or ramdisk" }
        val required = page + aligned(kernel, page) + aligned(ramdisk, page) + aligned(second, page)
        digest.update(header)
        val buffer = ByteArray(64 * 1024)
        var size = header.size.toLong()
        while (true) {
            val n = stream.read(buffer)
            if (n == -1) break
            if (n == 0) continue
            size += n
            require(size <= MAX_IMAGE_BYTES) { "Image exceeds 1 GiB inspection limit" }
            digest.update(buffer, 0, n)
        }
        require(size >= required) { "Image is truncated relative to header payload sizes" }
        return Result(
            sizeBytes = size,
            sha256 = digest.digest().joinToString("") { "%02x".format(it) },
            headerVersion = version,
            pageSizeBytes = page,
            kernelSizeBytes = kernel,
            ramdiskSizeBytes = ramdisk,
        )
    }

    fun checksumMatches(actualSha256: String, expected: String): Boolean {
        val normalized = expected.trim().lowercase()
        if (!Regex("[0-9a-f]{64}").matches(normalized)) return false
        val left = actualSha256.lowercase().toByteArray(Charsets.US_ASCII)
        val right = normalized.toByteArray(Charsets.US_ASCII)
        return MessageDigest.isEqual(left, right)
    }

    private fun aligned(bytes: Long, page: Long): Long = ((bytes + page - 1) / page) * page

    private fun u32(bytes: ByteArray, start: Int): Long =
        ByteBuffer.wrap(bytes, start, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xffff_ffffL
}
