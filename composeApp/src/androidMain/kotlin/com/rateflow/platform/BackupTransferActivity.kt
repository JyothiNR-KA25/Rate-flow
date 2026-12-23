package com.rateflow.platform

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred

internal object BackupTransferCoordinator {
    private var pending: CompletableDeferred<PlatformTextResult>? = null

    suspend fun export(context: Context, suggestedFileName: String, content: String): PlatformActionResult {
        val deferred = begin() ?: return PlatformActionResult(false, "Another backup operation is already active.")
        return runCatching {
            val temporary = File(context.cacheDir, "rateflow-backup-${UUID.randomUUID()}.tmp")
            temporary.writeText(content)
            context.startActivity(
                Intent(context, BackupTransferActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(EXTRA_MODE, MODE_EXPORT)
                    putExtra(EXTRA_FILE_NAME, suggestedFileName)
                    putExtra(EXTRA_TEMPORARY_PATH, temporary.absolutePath)
                },
            )
            val result = deferred.await()
            PlatformActionResult(result.succeeded, result.message)
        }.getOrElse { error ->
            complete(PlatformTextResult(false, error.message ?: "Backup export failed."))
            PlatformActionResult(false, error.message ?: "Backup export failed.")
        }
    }

    suspend fun import(context: Context): PlatformTextResult {
        val deferred = begin() ?: return PlatformTextResult(false, "Another backup operation is already active.")
        return runCatching {
            context.startActivity(
                Intent(context, BackupTransferActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(EXTRA_MODE, MODE_IMPORT)
                },
            )
            deferred.await()
        }.getOrElse { error ->
            complete(PlatformTextResult(false, error.message ?: "Backup import failed."))
            PlatformTextResult(false, error.message ?: "Backup import failed.")
        }
    }

    @Synchronized
    private fun begin(): CompletableDeferred<PlatformTextResult>? {
        if (pending?.isActive == true) return null
        return CompletableDeferred<PlatformTextResult>().also { pending = it }
    }

    @Synchronized
    fun complete(result: PlatformTextResult) {
        pending?.complete(result)
        pending = null
    }

    const val EXTRA_MODE = "mode"
    const val EXTRA_FILE_NAME = "file_name"
    const val EXTRA_TEMPORARY_PATH = "temporary_path"
    const val MODE_EXPORT = "export"
    const val MODE_IMPORT = "import"
}

class BackupTransferActivity : Activity() {
    private var completion: PlatformTextResult? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent.getStringExtra(BackupTransferCoordinator.EXTRA_MODE)) {
            BackupTransferCoordinator.MODE_EXPORT -> startActivityForResult(
                Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/octet-stream"
                    putExtra(Intent.EXTRA_TITLE, intent.getStringExtra(BackupTransferCoordinator.EXTRA_FILE_NAME) ?: "RateFlow-backup.rfbackup")
                },
                REQUEST_EXPORT,
            )
            BackupTransferCoordinator.MODE_IMPORT -> startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/octet-stream"
                },
                REQUEST_IMPORT,
            )
            else -> finishWith(PlatformTextResult(false, "Unknown backup operation."))
        }
    }

    @Deprecated("Deprecated in Android SDK; retained for this isolated transient activity.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) {
            finishWith(PlatformTextResult(false, "Backup operation cancelled."))
            return
        }
        runCatching {
            when (requestCode) {
                REQUEST_EXPORT -> exportTo(data.data!!)
                REQUEST_IMPORT -> importFrom(data.data!!)
                else -> PlatformTextResult(false, "Unknown backup result.")
            }
        }.onSuccess(::finishWith).onFailure { error ->
            finishWith(PlatformTextResult(false, error.message ?: "Backup operation failed."))
        }
    }

    private fun exportTo(uri: Uri): PlatformTextResult {
        val path = intent.getStringExtra(BackupTransferCoordinator.EXTRA_TEMPORARY_PATH) ?: error("Temporary backup is unavailable.")
        val temporary = File(path)
        contentResolver.openOutputStream(uri, "w")?.use { output -> temporary.inputStream().use { it.copyTo(output) } }
            ?: error("Selected backup destination cannot be opened.")
        temporary.delete()
        return PlatformTextResult(true, "Encrypted backup exported.")
    }

    private fun importFrom(uri: Uri): PlatformTextResult {
        val content = contentResolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_BACKUP_BYTES) { "Backup exceeds the 10 MB safety limit." }
                output.write(buffer, 0, count)
            }
            output.toByteArray().decodeToString()
        } ?: error("Selected backup cannot be opened.")
        return PlatformTextResult(true, "Encrypted backup selected.", content)
    }

    private fun finishWith(result: PlatformTextResult) {
        completion = result
        finish()
    }

    override fun onDestroy() {
        val result = completion ?: if (isFinishing) {
            PlatformTextResult(false, "Backup operation cancelled.")
        } else {
            null
        }
        completion = null
        super.onDestroy()
        result?.let(BackupTransferCoordinator::complete)
    }

    private companion object {
        const val REQUEST_EXPORT = 101
        const val REQUEST_IMPORT = 102
        const val MAX_BACKUP_BYTES = 10 * 1024 * 1024
    }
}