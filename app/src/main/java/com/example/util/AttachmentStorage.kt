package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.model.AttachmentEntity
import com.example.data.model.ResidentEntity
import com.example.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.UUID

object AttachmentStorage {
    private const val DIR_NAME = "attachments"
    private const val MAX_IMAGE_DIM_PX = 960
    private const val TARGET_SYNC_MAX_BYTES = 340_000
    private const val MAX_LOCAL_DOC_BYTES = 1_800_000

    const val MAX_BASE64_CHARS_FOR_SYNC = 600_000

    private fun baseDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun sanitizeFileName(raw: String): String {
        val base = File(raw).name
        val cleaned = base.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return cleaned.take(120).ifBlank { "${UUID.randomUUID()}.bin" }
    }

    fun resolveFile(context: Context, localFileName: String): File? {
        if (localFileName.isBlank()) return null
        val root = baseDir(context)
        val safeName = sanitizeFileName(localFileName)
        val target = File(root, safeName)
        return runCatching {
            val rootCanonical = root.canonicalPath + File.separator
            if (target.canonicalPath.startsWith(rootCanonical)) target else null
        }.getOrNull()
    }

    fun createTempCameraUri(context: Context): Uri? {
        return runCatching {
            val cameraDir = File(context.applicationContext.cacheDir, "camera")
            if (!cameraDir.exists()) cameraDir.mkdirs()
            val photoFile = File(cameraDir, "capture_${System.currentTimeMillis()}.jpg")
            FileProvider.getUriForFile(
                context.applicationContext,
                "${context.applicationContext.packageName}.fileprovider",
                photoFile
            )
        }.getOrNull()
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        ownerType: String,
        ownerSyncId: String,
        originRole: UserRole
    ): Result<AttachmentEntity> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.applicationContext.contentResolver
            val rawMime = resolver.getType(uri) ?: "application/octet-stream"
            val displayName = queryDisplayName(context, uri)
                ?: if (rawMime.startsWith("image/")) "photo_${System.currentTimeMillis()}.jpg"
                else "piece_${System.currentTimeMillis()}"

            val syncId = UUID.randomUUID().toString()
            val isImage = rawMime.startsWith("image/")
            val ext = when {
                isImage -> "jpg"
                rawMime.contains("pdf") -> "pdf"
                displayName.contains('.') -> displayName.substringAfterLast('.').lowercase(Locale.US).take(6)
                else -> "bin"
            }
            val safeFileName = sanitizeFileName("${syncId}.$ext")
            val dest = resolveFile(context, safeFileName)
                ?: return@withContext Result.failure(SecurityException("Chemin de fichier invalide"))

            val bytes: ByteArray
            val finalMime: String

            if (isImage) {
                bytes = compressImageFromUri(context, uri)
                    ?: return@withContext Result.failure(IllegalArgumentException("Impossible de lire cette image."))
                finalMime = "image/jpeg"
            } else {
                val rawBytes = resolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_LOCAL_DOC_BYTES) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Fichier trop volumineux (max 1,8 Mo).")
                            )
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                } ?: return@withContext Result.failure(IllegalArgumentException("Impossible d'ouvrir ce fichier."))
                bytes = rawBytes
                finalMime = rawMime
            }

            dest.writeBytes(bytes)
            val now = System.currentTimeMillis()
            Result.success(
                AttachmentEntity(
                    syncId = syncId,
                    ownerType = ownerType,
                    ownerSyncId = ownerSyncId,
                    displayName = displayName.take(180),
                    mimeType = finalMime,
                    localFileName = safeFileName,
                    byteSize = bytes.size.toLong(),
                    createdAt = now,
                    updatedAt = now,
                    isDeleted = false,
                    originDevice = originRole.name,
                    isPendingSync = true
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun compressImageFromUri(context: Context, uri: Uri): ByteArray? {
        val resolver = context.applicationContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_IMAGE_DIM_PX * 2 ||
            bounds.outHeight / sampleSize > MAX_IMAGE_DIM_PX * 2
        ) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val maxSide = maxOf(rawBitmap.width, rawBitmap.height)
        val scaled = if (maxSide > MAX_IMAGE_DIM_PX) {
            val ratio = MAX_IMAGE_DIM_PX.toFloat() / maxSide.toFloat()
            val w = (rawBitmap.width * ratio).toInt().coerceAtLeast(1)
            val h = (rawBitmap.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(rawBitmap, w, h, true).also {
                if (it !== rawBitmap) rawBitmap.recycle()
            }
        } else {
            rawBitmap
        }

        return try {
            var quality = 74
            var output: ByteArray
            do {
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                output = baos.toByteArray()
                quality -= 12
            } while (output.size > TARGET_SYNC_MAX_BYTES && quality >= 28)
            output
        } finally {
            scaled.recycle()
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.applicationContext.contentResolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    suspend fun readBase64ForSync(context: Context, localFileName: String): String? =
        withContext(Dispatchers.IO) {
            val file = resolveFile(context, localFileName) ?: return@withContext null
            if (!file.exists() || !file.isFile) return@withContext null
            if (file.length() > 450_000L) return@withContext null
            runCatching {
                val bytes = file.readBytes()
                val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                if (encoded.length <= MAX_BASE64_CHARS_FOR_SYNC) encoded else null
            }.getOrNull()
        }

    suspend fun writeBase64FromSync(
        context: Context,
        localFileName: String,
        contentBase64: String
    ): Long? = withContext(Dispatchers.IO) {
        if (contentBase64.isBlank() || contentBase64.length > MAX_BASE64_CHARS_FOR_SYNC + 100_000) {
            return@withContext null
        }
        val target = resolveFile(context, localFileName) ?: return@withContext null
        runCatching {
            val bytes = Base64.decode(contentBase64, Base64.NO_WRAP)
            if (bytes.size > MAX_LOCAL_DOC_BYTES) return@withContext null
            target.writeBytes(bytes)
            bytes.size.toLong()
        }.getOrNull()
    }

    suspend fun deleteLocalFile(context: Context, localFileName: String) =
        withContext(Dispatchers.IO) {
            resolveFile(context, localFileName)?.takeIf { it.exists() }?.delete()
        }

    fun formatByteSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes o"
            bytes < 1024L * 1024L -> "${bytes / 1024L} Ko"
            else -> String.format(Locale.FRENCH, "%.1f Mo", bytes / (1024f * 1024f))
        }
    }

    /**
     * Incrémente le dernier groupe numérique d'un numéro d'appartement existant
     * en conservant son préfixe, suffixe et zéro-padding éventuel.
     * Ex: A-202 -> A-203, A-09 -> A-10, 12 -> 13, Appt 04 -> Appt 05.
     */
    fun incrementApartmentNumber(
        baseApartmentNumber: String,
        existingResidents: List<ResidentEntity>
    ): String {
        val trimmed = baseApartmentNumber.trim()
        val existingUpper = existingResidents.map { it.apartmentNumber.trim().uppercase(Locale.US) }.toSet()
        val allMatches = Regex("\\d+").findAll(trimmed).toList()
        if (allMatches.isEmpty()) {
            var idx = 2
            var candidate = if (trimmed.isNotEmpty()) "$trimmed $idx" else "A-101"
            while (candidate.uppercase(Locale.US) in existingUpper && idx < 500) {
                idx++
                candidate = if (trimmed.isNotEmpty()) "$trimmed $idx" else "A-${100 + idx}"
            }
            return candidate
        }

        val lastMatch = allMatches.last()
        val prefix = trimmed.substring(0, lastMatch.range.first)
        val suffix = trimmed.substring(lastMatch.range.last + 1)
        val digits = lastMatch.value
        val minWidth = digits.length
        var nextVal = (digits.toIntOrNull() ?: 0) + 1

        fun formatCandidate(v: Int): String {
            val numStr = if (digits.startsWith("0") && minWidth > 1) {
                v.toString().padStart(minWidth, '0')
            } else {
                v.toString()
            }
            return "$prefix$numStr$suffix"
        }

        var candidate = formatCandidate(nextVal)
        var guard = 0
        while (candidate.uppercase(Locale.US) in existingUpper && guard < 500) {
            nextVal++
            candidate = formatCandidate(nextVal)
            guard++
        }
        return candidate
    }

    /**
     * Propose automatiquement le prochain numéro d'appartement disponible :
     * part du dernier voisin de la liste (si présent et cohérent avec le bloc/étage),
     * sinon calcule la suite selon le bloc et l'étage sélectionnés.
     */
    fun suggestNextApartmentNumber(
        residents: List<ResidentEntity>,
        building: String,
        floor: Int,
        anchorResident: ResidentEntity? = residents.lastOrNull()
    ): String {
        val cleanBuilding = building.trim()
        if (anchorResident != null &&
            anchorResident.building.equals(cleanBuilding, ignoreCase = true) &&
            anchorResident.floor == floor &&
            anchorResident.apartmentNumber.isNotBlank()
        ) {
            return incrementApartmentNumber(anchorResident.apartmentNumber, residents)
        }

        val prefix = run {
            val tokens = cleanBuilding.split(Regex("[\\s._-]+")).filter { it.isNotBlank() }
            val meaningful = tokens.lastOrNull()?.uppercase(Locale.US) ?: "A"
            if (meaningful.length <= 2) meaningful else meaningful.first().toString()
        }

        val existingUpper = residents.map { it.apartmentNumber.trim().uppercase(Locale.US) }.toSet()
        val safeFloor = floor.coerceIn(0, 99)

        val sameBlockAndFloorNums = residents
            .filter { it.building.equals(cleanBuilding, ignoreCase = true) || it.apartmentNumber.startsWith("$prefix-", ignoreCase = true) }
            .mapNotNull { res ->
                val normalized = res.apartmentNumber.trim().uppercase(Locale.US)
                val match = Regex("^([A-Z0-9]+)-(\\d+)$").find(normalized) ?: return@mapNotNull null
                val numStr = match.groupValues[2]
                val num = numStr.toIntOrNull() ?: return@mapNotNull null
                if (safeFloor > 0 && num / 100 == safeFloor) num
                else if (safeFloor == 0 && num < 100) num
                else null
            }

        var nextNum = if (sameBlockAndFloorNums.isNotEmpty()) {
            sameBlockAndFloorNums.max() + 1
        } else {
            if (safeFloor > 0) safeFloor * 100 + 1 else 1
        }

        var candidate = formatApt(prefix, nextNum, safeFloor)
        var guard = 0
        while (candidate in existingUpper && guard < 200) {
            nextNum++
            candidate = formatApt(prefix, nextNum, safeFloor)
            guard++
        }
        return candidate
    }

    private fun formatApt(prefix: String, num: Int, floor: Int): String {
        return if (floor == 0 && num < 100) {
            "$prefix-${String.format(Locale.US, "%02d", num)}"
        } else {
            "$prefix-$num"
        }
    }
}
