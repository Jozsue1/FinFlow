package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

/**
 * Fetches HD vehicle photographs from Wikimedia Commons & Wikipedia public REST APIs
 * based on vehicle make, model, and year without requiring any API keys.
 */
object VehicleImageFetcher {

    private val memoryCache = ConcurrentHashMap<String, String>()
    private const val USER_AGENT = "FinFlowAndroid/1.0 (https://finflow.app; contact@finflow.app)"

    private fun stripAccents(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    private fun isAcceptablePhotoUrl(url: String, mime: String = "", width: Int = 0): Boolean {
        if (!url.startsWith("https://")) return false
        val lower = url.lowercase()
        if (lower.endsWith(".svg") || lower.endsWith(".gif") || lower.endsWith(".tif") || lower.endsWith(".tiff")) {
            return false
        }
        val rejectedTokens = listOf("logo", "badge", "emblem", "flag", "icon", "map", "diagram", "interior", "dashboard", "engine", "wheel_only")
        if (rejectedTokens.any { lower.contains(it) }) return false
        if (mime.isNotBlank() && !mime.startsWith("image/jpeg") && !mime.startsWith("image/png") && !mime.startsWith("image/webp")) {
            return false
        }
        if (width in 1..499) return false
        return true
    }

    suspend fun fetchHdVehicleImageUrl(
        make: String,
        model: String,
        year: Int,
        forceRefresh: Boolean = false
    ): String? = withContext(Dispatchers.IO) {
        val cleanMake = stripAccents(make.trim())
        val cleanModel = stripAccents(model.trim())
        val cacheKey = "${cleanMake.lowercase()}|${cleanModel.lowercase()}|$year"
        if (!forceRefresh) {
            memoryCache[cacheKey]?.takeIf { it.isNotBlank() }?.let { return@withContext it }
        }

        val queries = buildQueryChain(cleanMake, cleanModel, year)
        for (query in queries) {
            val commonsUrl = searchWikimediaCommons(query)
            if (!commonsUrl.isNullOrBlank()) {
                memoryCache[cacheKey] = commonsUrl
                return@withContext commonsUrl
            }
        }

        val wikiQueries = listOf(
            "$cleanMake $cleanModel",
            "$cleanMake ${cleanModel.split(" ").firstOrNull().orEmpty()}".trim()
        ).distinct().filter { it.isNotBlank() }

        for (wikiHost in listOf("en.wikipedia.org", "es.wikipedia.org")) {
            for (query in wikiQueries) {
                val wikiUrl = searchWikipediaPageImage(wikiHost, query)
                if (!wikiUrl.isNullOrBlank()) {
                    memoryCache[cacheKey] = wikiUrl
                    return@withContext wikiUrl
                }
            }
        }

        null
    }

    private fun buildQueryChain(make: String, model: String, year: Int): List<String> {
        val primaryModelWord = model.split(" ").firstOrNull().orEmpty()
        val isAveo = model.lowercase().contains("aveo")
        return buildList {
            if (isAveo && year >= 2024) {
                add("Chevrolet Aveo 2024 sedan")
                add("Chevrolet Aveo 2025")
                add("Chevrolet Sail 2024")
                add("Chevrolet Aveo sedan")
            }
            if (make.isNotBlank() && model.isNotBlank()) {
                add("$make $model $year")
                if (year >= 2024) add("$make $model ${year - 1}")
                add("$make $model")
            }
            if (make.isNotBlank() && primaryModelWord.isNotBlank() && primaryModelWord != model) {
                add("$make $primaryModelWord $year")
                add("$make $primaryModelWord sedan")
                add("$make $primaryModelWord")
            }
        }.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    }

    private fun searchWikimediaCommons(query: String): String? {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val endpoint = "https://commons.wikimedia.org/w/api.php" +
                "?action=query&generator=search&gsrnamespace=6&gsrsearch=$encoded" +
                "&gsrlimit=8&prop=imageinfo&iiprop=url|mime|size&iiurlwidth=1280&format=json"
            val jsonStr = httpGet(endpoint) ?: return null
            val root = JSONObject(jsonStr)
            val pages = root.optJSONObject("query")?.optJSONObject("pages") ?: return null
            val keys = pages.keys()
            var bestUrl: String? = null
            var bestScore = Int.MIN_VALUE

            while (keys.hasNext()) {
                val page = pages.optJSONObject(keys.next()) ?: continue
                val title = page.optString("title").lowercase()
                val imageInfoArr = page.optJSONArray("imageinfo") ?: continue
                val info = imageInfoArr.optJSONObject(0) ?: continue
                val mime = info.optString("mime")
                val origWidth = info.optInt("width", 0)
                val origHeight = info.optInt("height", 0)
                val thumbUrl = info.optString("thumburl")
                val origUrl = info.optString("url")
                val candidateUrl = if (thumbUrl.isNotBlank()) thumbUrl else origUrl
                if (!isAcceptablePhotoUrl(candidateUrl, mime, origWidth)) continue

                var score = 0
                if (origWidth >= 1200) score += 30
                if (origWidth > origHeight) score += 25 // Landscape car hero preferred
                if (title.contains("front") || title.contains("sedan") || title.contains("3/4") || title.contains("2024") || title.contains("2025")) {
                    score += 20
                }
                if (title.contains("rear") || title.contains("back")) score -= 10
                if (score > bestScore) {
                    bestScore = score
                    bestUrl = candidateUrl
                }
            }
            bestUrl
        }.getOrNull()
    }

    private fun searchWikipediaPageImage(host: String, query: String): String? {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val endpoint = "https://$host/w/api.php" +
                "?action=query&generator=search&gsrsearch=$encoded&gsrlimit=5" +
                "&prop=pageimages&piprop=thumbnail|original&pithumbsize=1280&format=json"
            val jsonStr = httpGet(endpoint) ?: return null
            val root = JSONObject(jsonStr)
            val pages = root.optJSONObject("query")?.optJSONObject("pages") ?: return null
            val keys = pages.keys()
            while (keys.hasNext()) {
                val page = pages.optJSONObject(keys.next()) ?: continue
                val thumb = page.optJSONObject("thumbnail")
                val thumbSource = thumb?.optString("source").orEmpty()
                val thumbWidth = thumb?.optInt("width", 0) ?: 0
                if (isAcceptablePhotoUrl(thumbSource, width = thumbWidth)) {
                    return thumbSource
                }
                val orig = page.optJSONObject("original")
                val origSource = orig?.optString("source").orEmpty()
                val origWidth = orig?.optInt("width", 0) ?: 0
                if (isAcceptablePhotoUrl(origSource, width = origWidth)) {
                    return origSource
                }
            }
            null
        }.getOrNull()
    }

    private fun httpGet(urlStr: String): String? {
        val conn = (URL(urlStr).openConnection() as? HttpURLConnection) ?: return null
        return try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 7000
            conn.readTimeout = 8000
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", "application/json")
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }
}
