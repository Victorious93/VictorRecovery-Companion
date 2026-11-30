package com.victorious.recovery

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * Read-only recovery artifact inspector. It does not request root, write partitions,
 * make network connections, request installation or claim that an image boots.
 */
class MainActivity : AppCompatActivity() {
    private var lastResult: RecoveryImageInspector.Result? = null
    private var inspecting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        val deviceReport = DevicePreflight.report(
            DeviceObservation(
                manufacturer = Build.MANUFACTURER,
                model = Build.MODEL,
                codename = Build.DEVICE,
                androidRelease = Build.VERSION.RELEASE,
                apiLevel = Build.VERSION.SDK_INT,
                securityPatch = Build.VERSION.SECURITY_PATCH,
                buildFingerprint = Build.FINGERPRINT,
            ),
        )
        findViewById<TextView>(R.id.device_preflight).text = deviceReport
        findViewById<Button>(R.id.share_preflight).setOnClickListener {
            // Only the owner can trigger this system sharesheet. No automatic upload,
            // SMS, analytics, cloud endpoint or privileged Android APIs.
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, deviceReport)
            }
            startActivity(Intent.createChooser(share, getString(R.string.share_preflight)))
        }
        findViewById<Button>(R.id.select_image).setOnClickListener {
            if (inspecting) return@setOnClickListener
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivityForResult(intent, IMAGE_REQUEST)
        }
        findViewById<Button>(R.id.compare_checksum).setOnClickListener {
            val expected = findViewById<EditText>(R.id.expected_sha256).text.toString()
            val result = lastResult
            val text = when {
                result == null -> getString(R.string.no_inspection)
                !Regex("[0-9a-fA-F]{64}").matches(expected.trim()) -> getString(R.string.invalid_checksum)
                RecoveryImageInspector.checksumMatches(result.sha256, expected) -> getString(R.string.checksum_match)
                else -> getString(R.string.checksum_mismatch)
            }
            findViewById<TextView>(R.id.checksum_status).text = text
        }
    }

    @Deprecated("Uses platform document picker for broad Android 26+ compatibility.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != IMAGE_REQUEST || resultCode != Activity.RESULT_OK) return
        val uri = data?.data ?: return
        lastResult = null
        inspecting = true
        findViewById<Button>(R.id.select_image).isEnabled = false
        findViewById<TextView>(R.id.inspection_result).text = getString(R.string.inspecting)
        findViewById<TextView>(R.id.checksum_status).text = ""
        Thread({
            val result = runCatching {
                contentResolver.openInputStream(uri)?.use(RecoveryImageInspector::inspect)
                    ?: error("Unable to open selected file")
            }
            runOnUiThread {
                inspecting = false
                if (isDestroyed) return@runOnUiThread
                findViewById<Button>(R.id.select_image).isEnabled = true
                lastResult = result.getOrNull()
                findViewById<TextView>(R.id.inspection_result).text = result.fold(
                    onSuccess = {
                        getString(
                            R.string.inspection_ok,
                            it.sizeBytes,
                            it.headerVersion,
                            it.pageSizeBytes,
                            it.kernelSizeBytes,
                            it.ramdiskSizeBytes,
                            it.recoveryDtboSizeBytes,
                            it.deviceTreeSizeBytes,
                            it.minimumDeclaredSizeBytes,
                            it.sha256,
                        )
                    },
                    onFailure = { getString(R.string.inspection_failed, it.message ?: "Invalid image") },
                )
            }
        }, "recovery-image-inspection").start()
    }

    companion object {
        private const val IMAGE_REQUEST = 1701
    }
}
