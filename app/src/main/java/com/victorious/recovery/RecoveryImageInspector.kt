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
        val recoveryDtboSizeBytes: Long,
        val deviceTreeSizeBytes: Long,
        val minimumDeclaredSizeBytes: Long,
    )

    /**
     * Streaming structural inspection; at most 64 KiB of image bytes in memory.
     * The caller retains ownership of [stream]. Recognizes legacy boot headers v0-v2.
     */
    fun inspect(stream: InputStream): Result {
        val first = ByteArray(48)
        readExactly(stream, first, 0, first.size)
        require(first.copyOfRange(0, 8).contentEquals("ANDROID!".toByteArray(Charsets.US_ASCII))) {
            "Not an Android boot image"
        }
        val page = u32(first, 36)
        val version = u32(first, 40)
        val kernel = u32(first, 8)
        val ramdisk = u32(first, 16)
        val second = u32(first, 24)
        require(version in 0..2) { "Unsupported boot image header version" }
        require(page in listOf(2048L, 4096L, 8192L, 16384L)) { "Invalid page size" }
        require(kernel > 0 && ramdisk > 0) { "Empty kernel or ramdisk" }

        // Read the remainder of one page, which contains the full v2 header
        // (1660 bytes). This also avoids hashing any header bytes twice.
        val headerPage = ByteArray(page.toInt())
        first.copyInto(headerPage)
        readExactly(stream, headerPage, first.size, headerPage.size - first.size)
        val legacyBase = page + aligned(kernel, page) + aligned(ramdisk, page) + aligned(second, page)
        var minimumSize = legacyBase
        var recoveryDtbo = 0L
        var dtb = 0L
        if (version >= 1) {
            recoveryDtbo = u32(headerPage, 1632)
            val offset = u64(headerPage, 1636)
            val headerSize = u32(headerPage, 1644)
            require(headerSize == if (version == 1L) 1648L else 1660L) {
                "Invalid declared boot header size"
            }
            if (recoveryDtbo > 0) {
                require(offset >= legacyBase && offset % page == 0L && offset <= MAX_IMAGE_BYTES) {
                    "Recovery DTBO offset overlaps payload or is not page-aligned"
                }
                minimumSize = offset + aligned(recoveryDtbo, page)
            }
        }
        if (version == 2L) {
            dtb = u32(headerPage, 1648)
            require(dtb > 0) { "Boot header v2 is missing its device tree blob" }
            minimumSize += aligned(dtb, page)
        }
        require(minimumSize <= MAX_IMAGE_BYTES) { "Declared image exceeds 1 GiB inspection limit" }

        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(headerPage)
        val buffer = ByteArray(64 * 1024)
        var size = page
        while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            if (read == 0) continue
            size += read
            require(size <= MAX_IMAGE_BYTES) { "Image exceeds 1 GiB inspection limit" }
            digest.update(buffer, 0, read)
        }
        require(size >= minimumSize) { "Image is truncated relative to declared payload sections" }

        return Result(
            sizeBytes = size,
            sha256 = digest.digest().joinToString("") { "%02x".format(it) },
            headerVersion = version,
            pageSizeBytes = page,
            kernelSizeBytes = kernel,
            ramdiskSizeBytes = ramdisk,
            recoveryDtboSizeBytes = recoveryDtbo,
            deviceTreeSizeBytes = dtb,
            minimumDeclaredSizeBytes = minimumSize,
        )
    }

    fun checksumMatches(actualSha256: String, expected: String): Boolean {
        val normalized = expected.trim().lowercase()
        if (!Regex("[0-9a-f]{64}").matches(normalized)) return false
        return MessageDigest.isEqual(
            actualSha256.lowercase().toByteArray(Charsets.US_ASCII),
            normalized.toByteArray(Charsets.US_ASCII),
        )
    }

    private fun readExactly(stream: InputStream, target: ByteArray, start: Int, count: Int) {
        var read = 0
        while (read < count) {
            val amount = stream.read(target, start + read, count - read)
            require(amount > 0) { "File truncated within Android boot header" }
            read += amount
        }
    }

    private fun aligned(bytes: Long, page: Long): Long = ((bytes + page - 1) / page) * page

    private fun u32(bytes: ByteArray, start: Int): Long =
        ByteBuffer.wrap(bytes, start, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xffff_ffffL

    private fun u64(bytes: ByteArray, start: Int): Long =
        ByteBuffer.wrap(bytes, start, 8).order(ByteOrder.LITTLE_ENDIAN).long.also {
            require(it >= 0) { "Recovery DTBO offset exceeds supported bounds" }
        }
}
