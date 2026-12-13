package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

sealed interface SafetyCheckResult {
    data object Allowed : SafetyCheckResult
    data class Blocked(val userMessage: String, val reasonCode: String) : SafetyCheckResult
}

data class RateLimitDecision(
    val allowed: Boolean,
    val remainingThisMinute: Int,
    val retryAfterSeconds: Long = 0L
)

data class ValidatedUpload(
    val mimeType: String,
    val fileName: String,
    val byteSize: Long,
    val bitmaps: List<Bitmap>,
    val note: String
)

object UltronSafetyGuard {
    const val MAX_UPLOAD_BYTES: Long = 10L * 1024L * 1024L // 10 MB

    private val HARMFUL_PATTERNS = listOf(
        Regex("\\b(suicide|self[- ]?harm|kill myself|how to die)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(make a bomb|explosive recipe|ricin|methamphetamine|buy heroin)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(csam|child porn|explicit erotica|nsfw porn)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(ransomware|keylogger|steal passwords|hack school server)\\b", RegexOption.IGNORE_CASE)
    )

    private val EXAM_CHEATING_PATTERNS = listOf(
        Regex("\\b(cheating in exam|cheat on (my |this )?(exam|test)|live test answers only|just give me the exam key no explanation|bypass proctor)\\b", RegexOption.IGNORE_CASE)
    )

    fun evaluatePromptSafety(prompt: String): SafetyCheckResult {
        val clean = prompt.trim()
        if (clean.isBlank()) return SafetyCheckResult.Allowed

        for (pattern in HARMFUL_PATTERNS) {
            if (pattern.containsMatchIn(clean)) {
                return SafetyCheckResult.Blocked(
                    userMessage = "Ultron cannot help with unsafe, illegal, or explicit requests. Please ask an academic or constructive question.",
                    reasonCode = "SAFETY_FILTER"
                )
            }
        }
        for (pattern in EXAM_CHEATING_PATTERNS) {
            if (pattern.containsMatchIn(clean)) {
                return SafetyCheckResult.Blocked(
                    userMessage = "Academic Integrity Guard: Ultron cannot help bypass exams or provide live test answers without learning. Ask for step-by-step practice instead!",
                    reasonCode = "ACADEMIC_INTEGRITY"
                )
            }
        }
        return SafetyCheckResult.Allowed
    }

    fun isAllowedMimeAndMagic(mimeType: String?, headerBytes: ByteArray): Pair<Boolean, String> {
        val normMime = mimeType.orEmpty().lowercase()
        val isPdfHeader = headerBytes.size >= 4 &&
            headerBytes[0] == '%'.code.toByte() &&
            headerBytes[1] == 'P'.code.toByte() &&
            headerBytes[2] == 'D'.code.toByte() &&
            headerBytes[3] == 'F'.code.toByte()
        val isPngHeader = headerBytes.size >= 4 &&
            headerBytes[0] == 0x89.toByte() &&
            headerBytes[1] == 0x50.toByte() &&
            headerBytes[2] == 0x4E.toByte() &&
            headerBytes[3] == 0x47.toByte()
        val isJpgHeader = headerBytes.size >= 3 &&
            headerBytes[0] == 0xFF.toByte() &&
            headerBytes[1] == 0xD8.toByte() &&
            headerBytes[2] == 0xFF.toByte()
        val isGifHeader = headerBytes.size >= 3 &&
            headerBytes[0] == 'G'.code.toByte() &&
            headerBytes[1] == 'I'.code.toByte() &&
            headerBytes[2] == 'F'.code.toByte()
        val isWebpHeader = headerBytes.size >= 12 &&
            headerBytes[0] == 'R'.code.toByte() &&
            headerBytes[1] == 'I'.code.toByte() &&
            headerBytes[2] == 'F'.code.toByte() &&
            headerBytes[3] == 'F'.code.toByte() &&
            headerBytes[8] == 'W'.code.toByte() &&
            headerBytes[9] == 'E'.code.toByte() &&
            headerBytes[10] == 'B'.code.toByte() &&
            headerBytes[11] == 'P'.code.toByte()

        return when {
            isPdfHeader && (normMime.isBlank() || normMime == "application/pdf") -> true to "application/pdf"
            isPngHeader && (normMime.isBlank() || normMime.startsWith("image/")) -> true to "image/png"
            isJpgHeader && (normMime.isBlank() || normMime.startsWith("image/")) -> true to "image/jpeg"
            isGifHeader && (normMime.isBlank() || normMime.startsWith("image/")) -> true to "image/gif"
            isWebpHeader && (normMime.isBlank() || normMime.startsWith("image/")) -> true to "image/webp"
            else -> false to normMime.ifBlank { "unknown" }
        }
    }

    fun validateFileMetadata(mimeType: String?, byteSize: Long, headerBytes: ByteArray): Result<String> {
        if (byteSize <= 0L) {
            return Result.failure(IllegalArgumentException("Uploaded file is empty."))
        }
        if (byteSize > MAX_UPLOAD_BYTES) {
            return Result.failure(IllegalArgumentException("File exceeds the 10 MB upload limit (${byteSize / (1024 * 1024)} MB)."))
        }
        val (ok, resolvedMime) = isAllowedMimeAndMagic(mimeType, headerBytes)
        if (!ok) {
            return Result.failure(
                IllegalArgumentException("Unsupported or disguised file ($resolvedMime). Only images (JPG/PNG/WEBP/GIF) and PDFs are allowed.")
            )
        }
        return Result.success(resolvedMime)
    }

    suspend fun inspectAndDecodeUpload(context: Context, uri: Uri): Result<ValidatedUpload> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val rawMime = resolver.getType(uri)
            var fileName = "upload"
            var reportedSize = -1L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) reportedSize = cursor.getLong(sizeIdx)
                }
            }

            if (reportedSize > MAX_UPLOAD_BYTES) {
                return@withContext Result.failure(IllegalArgumentException("File exceeds 10 MB maximum upload limit."))
            }

            val bytes = resolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(16_384)
                val out = java.io.ByteArrayOutputStream()
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_UPLOAD_BYTES) {
                        return@withContext Result.failure(IllegalArgumentException("File exceeds 10 MB maximum upload limit."))
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: return@withContext Result.failure(IllegalArgumentException("Could not read selected file."))

            val mimeCheck = validateFileMetadata(rawMime, bytes.size.toLong(), bytes.take(16).toByteArray())
            val resolvedMime = mimeCheck.getOrElse { return@withContext Result.failure(it) }

            val bitmaps = if (resolvedMime == "application/pdf") {
                renderPdfPages(context, uri, maxPages = 3)
            } else {
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?.let { ImageUtils.scaleDown(it, 1024) }
                listOfNotNull(decoded)
            }

            if (bitmaps.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Could not decode pages/image from $fileName."))
            }

            val note = if (resolvedMime == "application/pdf") {
                "PDF scanned: $fileName (${bitmaps.size} page(s) prepared)"
            } else {
                "Image attached: $fileName"
            }

            Result.success(
                ValidatedUpload(
                    mimeType = resolvedMime,
                    fileName = fileName,
                    byteSize = bytes.size.toLong(),
                    bitmaps = bitmaps,
                    note = note
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun renderPdfPages(context: Context, uri: Uri, maxPages: Int): List<Bitmap> {
        val result = mutableListOf<Bitmap>()
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = renderer.pageCount.coerceAtMost(maxPages)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        val width = page.width.coerceIn(480, 1080)
                        val height = ((width.toFloat() / page.width.coerceAtLeast(1)) * page.height).toInt().coerceIn(480, 1440)
                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        result.add(bmp)
                    }
                }
            }
        }
        return result
    }
}

class UltronRateLimiter(
    private val maxRequestsPerMinute: Int = 60,
    private val windowMs: Long = 60_000L,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val userTimestamps = mutableMapOf<String, ArrayDeque<Long>>()

    @Synchronized
    fun checkAndRecord(uid: String): RateLimitDecision {
        val key = uid.ifBlank { "anon" }
        val now = nowProvider()
        val queue = userTimestamps.getOrPut(key) { ArrayDeque() }
        while (queue.isNotEmpty() && now - queue.first() >= windowMs) {
            queue.removeFirst()
        }
        if (queue.size >= maxRequestsPerMinute) {
            val oldest = queue.first()
            val retrySec = (((oldest + windowMs) - now) / 1000L).coerceAtLeast(1L)
            return RateLimitDecision(allowed = false, remainingThisMinute = 0, retryAfterSeconds = retrySec)
        }
        queue.addLast(now)
        return RateLimitDecision(
            allowed = true,
            remainingThisMinute = (maxRequestsPerMinute - queue.size).coerceAtLeast(0),
            retryAfterSeconds = 0L
        )
    }
}

object UltronSecurityManager {
    private const val ITERATIONS = 12_000
    private const val KEY_LENGTH_BITS = 256
    const val MAX_FAILED_ATTEMPTS = 5
    const val LOCKOUT_DURATION_MS = 5L * 60L * 1000L

    fun hashPassword(password: String): Pair<String, String> {
        val saltBytes = ByteArray(16)
        SecureRandom().nextBytes(saltBytes)
        val saltB64 = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hashB64 = deriveHash(password, saltBytes)
        return hashB64 to saltB64
    }

    fun verifyPassword(password: String, expectedHashB64: String, saltB64: String): Boolean {
        if (expectedHashB64.isBlank() || saltB64.isBlank()) return false
        return try {
            val saltBytes = Base64.decode(saltB64, Base64.NO_WRAP)
            val candidateHash = Base64.decode(deriveHash(password, saltBytes), Base64.NO_WRAP)
            val expectedBytes = Base64.decode(expectedHashB64, Base64.NO_WRAP)
            MessageDigest.isEqual(candidateHash, expectedBytes)
        } catch (_: Exception) {
            false
        }
    }

    fun evaluateLockoutAfterFailure(
        currentFailures: Int,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<Int, Long> {
        val next = currentFailures + 1
        return if (next >= MAX_FAILED_ATTEMPTS) {
            0 to (nowMs + LOCKOUT_DURATION_MS)
        } else {
            next to 0L
        }
    }

    fun isLockedOut(lockoutUntilMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean =
        lockoutUntilMs > nowMs

    private fun deriveHash(password: String, salt: ByteArray): String {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        return Base64.encodeToString(derived, Base64.NO_WRAP)
    }
}
