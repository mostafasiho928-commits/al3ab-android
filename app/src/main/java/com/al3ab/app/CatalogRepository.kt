package com.al3ab.app

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class CatalogResult(
    val games: List<Game>,
    val source: String,
    val updatedAt: String
)

object CatalogRepository {
    // Bootstrap catalog currently lives in this repository. It can move to the
    // dedicated game-library repository without changing the catalog parser.
    const val CATALOG_URL =
        "https://raw.githubusercontent.com/mostafasiho928-commits/al3ab-android/main/catalog/catalog.json"

    private const val MAX_CATALOG_BYTES = 2 * 1024 * 1024

    fun load(context: Context): CatalogResult {
        var networkError: Exception? = null

        try {
            val connection = (URL(CATALOG_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Al3ab-Android")
            }

            val text = connection.useConnection {
                if (responseCode !in 200..299) {
                    throw IllegalStateException("HTTP $responseCode")
                }
                val bytes = inputStream.use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8 * 1024)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_CATALOG_BYTES) {
                            throw IllegalStateException("Catalog is too large")
                        }
                        output.write(buffer, 0, count)
                    }
                    output.toByteArray()
                }
                bytes.toString(Charsets.UTF_8)
            }

            val result = parse(text, "network")
            context.openFileOutput("catalog-cache.json", Context.MODE_PRIVATE).use {
                it.write(text.toByteArray(Charsets.UTF_8))
            }
            return result
        } catch (error: Exception) {
            networkError = error
        }

        val cache = context.getFileStreamPath("catalog-cache.json")
        if (cache.exists()) {
            try {
                return parse(cache.readText(Charsets.UTF_8), "cache")
            } catch (_: Exception) {
                // A damaged cache is ignored; the caller receives the network error.
            }
        }

        throw IllegalStateException(
            networkError?.message ?: "Catalog is unavailable",
            networkError
        )
    }

    private fun parse(text: String, source: String): CatalogResult {
        val root = JSONObject(text)
        val array = root.optJSONArray("games")
            ?: throw IllegalStateException("Catalog has no games array")
        val games = ArrayList<Game>(array.length())

        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id").trim()
            if (!id.matches(Regex("^[a-z0-9][a-z0-9-]{1,63}$"))) continue

            games += Game(
                id = id,
                name = item.optString("name", id).take(100),
                version = item.optString("version", "0.0.0").take(32),
                description = item.optString("description", "").take(1_000),
                category = item.optString("category", "other").take(40),
                iconUrl = item.optString("iconUrl", ""),
                packageUrl = item.optString("packageUrl", ""),
                sizeBytes = item.optLong("size", 0L).coerceAtLeast(0L),
                sha256 = item.optString("sha256", ""),
                offlineSupported = item.optBoolean("offlineSupported", false),
                availability = item.optString("availability", "coming_soon")
            )
        }

        return CatalogResult(
            games = games,
            source = source,
            updatedAt = root.optString("updatedAt", "")
        )
    }

    private inline fun <T> HttpURLConnection.useConnection(block: HttpURLConnection.() -> T): T {
        try {
            return block()
        } finally {
            disconnect()
        }
    }
}
