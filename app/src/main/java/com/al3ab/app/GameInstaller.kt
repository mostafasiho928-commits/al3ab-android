package com.al3ab.app

import android.content.Context
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

object GameInstaller {
    private const val MAX_DOWNLOAD_BYTES = 500L * 1024L * 1024L
    private const val MAX_EXTRACTED_BYTES = 512L * 1024L * 1024L
    private const val MAX_ENTRIES = 20_000

    fun installedGames(context: Context): List<InstalledGame> {
        val root = gamesRoot(context)
        if (!root.exists()) return emptyList()

        return root.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.mapNotNull { directory ->
                val infoFile = File(directory, "game-info.json")
                if (!File(directory, "index.html").isFile) return@mapNotNull null
                val info = runCatching { JSONObject(infoFile.readText()) }.getOrNull()
                InstalledGame(
                    id = directory.name,
                    name = info?.optString("name")?.takeIf { it.isNotBlank() } ?: directory.name,
                    version = info?.optString("version")?.takeIf { it.isNotBlank() } ?: "غير معروف",
                    directory = directory
                )
            }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()
    }

    fun delete(context: Context, id: String): Boolean {
        requireValidId(id)
        val target = File(gamesRoot(context), id)
        return !target.exists() || target.deleteRecursively()
    }

    fun install(
        context: Context,
        game: Game,
        onProgress: (downloaded: Long, total: Long, stage: String) -> Unit
    ) {
        requireValidId(game.id)
        require(game.canInstall) { "بيانات تنزيل اللعبة غير مكتملة أو غير آمنة" }
        require(game.sizeBytes in 1..MAX_DOWNLOAD_BYTES) { "حجم الحزمة غير صالح" }

        val packageUrl = URL(game.packageUrl)
        require(packageUrl.protocol.equals("https", ignoreCase = true)) {
            "يجب تنزيل الألعاب عبر HTTPS"
        }

        val gamesRoot = gamesRoot(context)
        if (!gamesRoot.exists() && !gamesRoot.mkdirs()) {
            throw IllegalStateException("تعذر إنشاء مجلد الألعاب")
        }

        val zipFile = File(context.cacheDir, "${game.id}.download.part")
        val tempDirectory = File(gamesRoot, ".${game.id}.installing")
        val targetDirectory = File(gamesRoot, game.id)
        val backupDirectory = File(gamesRoot, ".${game.id}.backup")

        zipFile.delete()
        tempDirectory.deleteRecursively()
        backupDirectory.deleteRecursively()

        try {
            val connection = (packageUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Al3ab-Android")
            }

            val digest = MessageDigest.getInstance("SHA-256")
            try {
                if (!connection.url.protocol.equals("https", ignoreCase = true)) {\n                    throw IllegalStateException("تم رفض تحويل التنزيل إلى اتصال غير آمن")\n                }\n                if (connection.responseCode !in 200..299) {
                    throw IllegalStateException("فشل التنزيل: HTTP ${connection.responseCode}")
                }

                val advertisedLength = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
                if (advertisedLength > MAX_DOWNLOAD_BYTES) {
                    throw IllegalStateException("حزمة اللعبة أكبر من الحد المسموح")
                }

                var downloaded = 0L
                BufferedInputStream(connection.inputStream).use { input ->
                    FileOutputStream(zipFile).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            downloaded += count
                            if (downloaded > MAX_DOWNLOAD_BYTES) {
                                throw IllegalStateException("تجاوز حجم التنزيل الحد المسموح")
                            }
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                            onProgress(downloaded, game.sizeBytes, "download")
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }

            if (zipFile.length() != game.sizeBytes) {
                throw IllegalStateException("حجم الملف لا يطابق بيانات الفهرس")
            }

            val actualHash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
            if (!actualHash.equals(game.sha256, ignoreCase = true)) {
                throw IllegalStateException("فشل التحقق من سلامة اللعبة (SHA-256)")
            }

            if (!tempDirectory.mkdirs()) {
                throw IllegalStateException("تعذر تجهيز مجلد التثبيت")
            }

            extractSafely(zipFile, tempDirectory) { extracted ->
                onProgress(extracted, MAX_EXTRACTED_BYTES, "extract")
            }

            if (!File(tempDirectory, "index.html").isFile) {
                throw IllegalStateException("الحزمة لا تحتوي على index.html في جذرها")
            }

            val info = JSONObject().apply {
                put("id", game.id)
                put("name", game.name)
                put("version", game.version)
                put("offlineSupported", game.offlineSupported)
                put("installedAt", System.currentTimeMillis())
            }
            File(tempDirectory, "game-info.json").writeText(info.toString(), Charsets.UTF_8)

            if (targetDirectory.exists() && !targetDirectory.renameTo(backupDirectory)) {
                throw IllegalStateException("تعذر حفظ النسخة المثبتة الحالية")
            }

            if (!tempDirectory.renameTo(targetDirectory)) {
                if (backupDirectory.exists()) backupDirectory.renameTo(targetDirectory)
                throw IllegalStateException("تعذر إنهاء تثبيت اللعبة")
            }

            backupDirectory.deleteRecursively()
            onProgress(game.sizeBytes, game.sizeBytes, "complete")
        } catch (error: Exception) {
            tempDirectory.deleteRecursively()
            if (backupDirectory.exists() && !targetDirectory.exists()) {
                backupDirectory.renameTo(targetDirectory)
            }
            throw error
        } finally {
            zipFile.delete()
        }
    }

    private fun extractSafely(
        zipFile: File,
        destination: File,
        onProgress: (Long) -> Unit
    ) {
        val rootPath = destination.canonicalPath + File.separator
        var totalBytes = 0L
        var entries = 0

        ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                if (entries > MAX_ENTRIES) {
                    throw IllegalStateException("الحزمة تحتوي على عدد مفرط من الملفات")
                }

                val normalizedName = entry.name.replace('\\', '/')
                if (normalizedName.startsWith("/") ||
                    normalizedName.split('/').any { it == ".." } ||
                    normalizedName.contains(':')
                ) {
                    throw IllegalStateException("مسار غير آمن داخل ملف ZIP")
                }

                val outputFile = File(destination, normalizedName)
                val canonicalPath = outputFile.canonicalPath
                if (!canonicalPath.startsWith(rootPath)) {
                    throw IllegalStateException("محاولة استخراج خارج مجلد اللعبة")
                }

                if (entry.isDirectory) {
                    if (!outputFile.exists() && !outputFile.mkdirs()) {
                        throw IllegalStateException("تعذر إنشاء مجلد داخل اللعبة")
                    }
                } else {
                    outputFile.parentFile?.let {
                        if (!it.exists() && !it.mkdirs()) {
                            throw IllegalStateException("تعذر إنشاء مجلد ملفات اللعبة")
                        }
                    }
                    BufferedOutputStream(FileOutputStream(outputFile)).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val count = zip.read(buffer)
                            if (count < 0) break
                            totalBytes += count
                            if (totalBytes > MAX_EXTRACTED_BYTES) {
                                throw IllegalStateException("الحجم بعد فك الضغط أكبر من الحد المسموح")
                            }
                            output.write(buffer, 0, count)
                        }
                    }
                    onProgress(totalBytes)
                }
                zip.closeEntry()
            }
        }
    }

    private fun gamesRoot(context: Context): File =
        File(context.filesDir, "games")

    private fun requireValidId(id: String) {
        require(id.matches(Regex("^[a-z0-9][a-z0-9-]{1,63}$"))) {
            "معرّف اللعبة غير صالح"
        }
    }
}
