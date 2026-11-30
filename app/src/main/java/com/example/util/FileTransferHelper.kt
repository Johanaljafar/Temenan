package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class PickedFilePayload(
    val fileName: String,
    val fileMime: String,
    val fileSize: Long,
    val bytes: ByteArray
)

object FileTransferHelper {
    suspend fun readPickedFile(context: Context, uri: Uri): Result<PickedFilePayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                var displayName = "lampiran"
                var reportedSize = -1L

                resolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx)?.trim().orEmpty()
                                .ifEmpty { "lampiran" }
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            reportedSize = cursor.getLong(sizeIdx)
                        }
                    }
                }

                if (reportedSize > ChatLogic.MAX_FIRESTORE_CHUNKED_FILE_BYTES) {
                    error("Ukuran file maksimal 5 MB untuk pengiriman langsung melalui Firestore.")
                }

                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Gagal membaca isi file yang dipilih.")

                if (bytes.isEmpty()) {
                    error("File kosong tidak dapat dikirim.")
                }
                if (bytes.size > ChatLogic.MAX_FIRESTORE_CHUNKED_FILE_BYTES) {
                    error("Ukuran file maksimal 5 MB untuk pengiriman langsung melalui Firestore.")
                }

                val mime = resolver.getType(uri)?.trim().orEmpty()
                    .ifEmpty { "application/octet-stream" }
                    .take(120)

                PickedFilePayload(
                    fileName = displayName.take(160),
                    fileMime = mime,
                    fileSize = bytes.size.toLong(),
                    bytes = bytes
                )
            }
        }

    fun splitBytesToBase64Chunks(bytes: ByteArray): List<String> {
        val chunkSize = ChatLogic.FILE_CHUNK_RAW_BYTES
        val chunks = mutableListOf<String>()
        var offset = 0
        while (offset < bytes.size) {
            val end = minOf(bytes.size, offset + chunkSize)
            val slice = bytes.copyOfRange(offset, end)
            chunks.add(Base64.encodeToString(slice, Base64.NO_WRAP))
            offset = end
        }
        return chunks
    }

    fun encodeInlineFileDataUri(bytes: ByteArray, mime: String): String {
        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return "data:$mime;base64,$b64"
    }

    fun decodeBase64DataOrRaw(input: String): ByteArray {
        val commaIdx = input.indexOf(',')
        val cleanB64 = if (input.startsWith("data:") && commaIdx > 0) {
            input.substring(commaIdx + 1)
        } else {
            input
        }
        return Base64.decode(cleanB64, Base64.DEFAULT)
    }

    suspend fun saveAndOpenFile(
        context: Context,
        fileName: String,
        mime: String,
        bytes: ByteArray
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
                .ifBlank { "theater_file" }
            val outFile = File(dir, safeName)
            outFile.writeBytes(bytes)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Buka $safeName").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
