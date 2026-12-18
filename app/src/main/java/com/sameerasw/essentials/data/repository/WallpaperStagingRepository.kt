/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Data & Repository Layer
 * File: WallpaperStagingRepository.kt
 * Description: Repository for staging tomorrow's wallpaper and synchronizing with GitHub & Unsplash.
 */

package com.sameerasw.essentials.data.repository

import com.google.gson.Gson
import com.sameerasw.essentials.domain.model.WallpaperInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64

class WallpaperStagingRepository(
    private val settingsRepository: SettingsRepository,
) {
    private val client = OkHttpClient()
    private val gson = Gson()
    private val collectionId = "LqO9knU9z2A"

    suspend fun fetchStagedQueue(): List<WallpaperInfo> =
        withContext(Dispatchers.IO) {
            githubToken()?.let { token ->
                runCatching { readStagedFile(token) }.getOrNull()?.let { return@withContext it.second }
            }
            val urls =
                listOf(
                    "https://sameerasw.com/unsplash-next.json",
                    "https://raw.githubusercontent.com/sameerasw/sameerasw.com/main/public/unsplash-next.json",
                )
            for (urlString in urls) {
                try {
                    val request =
                        Request.Builder()
                            .url(urlString)
                            .header("Cache-Control", "no-cache, no-store, must-revalidate")
                            .header("Pragma", "no-cache")
                            .build()

                    val response = client.newCall(request).execute()
                    if (!response.isSuccessful) continue

                    val body = response.body?.string() ?: continue
                    if (!body.trim().startsWith("{")) continue

                    val rawMap = gson.fromJson(body, Map::class.java) as? Map<*, *> ?: continue
                    return@withContext parseStagedQueue(rawMap)
                } catch (e: Exception) {
                    // Continue to next URL fallback
                }
            }
            emptyList()
        }

    private fun parseStagedQueue(rawMap: Map<*, *>): List<WallpaperInfo> {
        val entries = rawMap["queue"] as? List<*>
        if (entries != null) {
            return entries.filterIsInstance<Map<*, *>>().mapNotNull(::parseStagedEntry)
        }
        return listOfNotNull((rawMap["mobile"] as? Map<*, *>)?.let(::parseStagedEntry))
    }

    private fun parseStagedEntry(item: Map<*, *>): WallpaperInfo? {
        val id = item["id"] as? String ?: return null
        if (id.isBlank()) return null

        val urlMobile = item["url"] as? String ?: ""
        val author = item["author"] as? Map<*, *>

        return WallpaperInfo(
            id = id,
            url = urlMobile,
            urlMobile = urlMobile,
            urlFull = item["url_full"] as? String ?: "",
            authorName = author?.get("name") as? String ?: "",
            authorUsername = author?.get("username") as? String ?: "",
            authorLink = author?.get("link") as? String ?: "",
            photoLink = item["link"] as? String ?: "",
            updatedAt = item["updatedAt"] as? String ?: "",
        )
    }

    suspend fun fetchMobileHistory(): Set<String> =
        withContext(Dispatchers.IO) {
            val urls =
                listOf(
                    "https://sameerasw.com/unsplash-mobile-history.json",
                    "https://raw.githubusercontent.com/sameerasw/sameerasw.com/main/public/unsplash-mobile-history.json",
                    "https://raw.githubusercontent.com/sameerasw/sameerasw.com/main/.github/scripts/unsplash-mobile-history.json",
                )
            for (urlString in urls) {
                try {
                    val request =
                        Request.Builder()
                            .url(urlString)
                            .header("Cache-Control", "no-cache, no-store, must-revalidate")
                            .header("Pragma", "no-cache")
                            .build()

                    val response = client.newCall(request).execute()
                    if (!response.isSuccessful) continue

                    val body = response.body?.string() ?: continue
                    if (!body.trim().startsWith("[")) continue

                    val list = gson.fromJson(body, List::class.java) as? List<*> ?: continue
                    val result = list.filterIsInstance<String>().toSet()
                    if (result.isNotEmpty()) {
                        return@withContext result
                    }
                } catch (e: Exception) {
                    // Continue to next URL fallback
                }
            }
            emptySet()
        }

    suspend fun fetchCollectionTotalPages(accessKey: String): Int =
        withContext(Dispatchers.IO) {
            try {
                val url = "https://api.unsplash.com/collections/$collectionId"
                val request =
                    Request.Builder()
                        .url(url)
                        .header("Authorization", "Client-ID $accessKey")
                        .header("Accept-Version", "v1")
                        .build()

                val response = client.newCall(request).execute()
                if (!response.isSuccessful) return@withContext 0

                val body = response.body?.string() ?: return@withContext 0
                val collection = gson.fromJson(body, Map::class.java) as? Map<*, *> ?: return@withContext 0
                val totalPhotos = (collection["total_photos"] as? Number)?.toInt() ?: 0
                Math.ceil(totalPhotos / 30.0).toInt()
            } catch (e: Exception) {
                e.printStackTrace()
                0
            }
        }

    suspend fun fetchCollectionPhotos(accessKey: String, page: Int = 1): List<WallpaperInfo> =
        withContext(Dispatchers.IO) {
            try {
                val url = "https://api.unsplash.com/collections/$collectionId/photos?per_page=30&page=$page"
                val request =
                    Request.Builder()
                        .url(url)
                        .header("Authorization", "Client-ID $accessKey")
                        .header("Accept-Version", "v1")
                        .build()

                val response = client.newCall(request).execute()
                if (!response.isSuccessful) return@withContext emptyList()

                val body = response.body?.string() ?: return@withContext emptyList()
                val photos = gson.fromJson(body, List::class.java) as? List<*> ?: return@withContext emptyList()

                photos.filterIsInstance<Map<*, *>>().mapNotNull(::parsePhoto)
            } catch (e: Exception) {
                e.printStackTrace()
                emptyList()
            }
        }

    suspend fun fetchRandomCollectionPhotos(accessKey: String, count: Int = 30): List<WallpaperInfo> =
        withContext(Dispatchers.IO) {
            try {
                val url = "https://api.unsplash.com/photos/random?collections=$collectionId&orientation=portrait&count=$count"
                val request =
                    Request.Builder()
                        .url(url)
                        .header("Authorization", "Client-ID $accessKey")
                        .header("Accept-Version", "v1")
                        .header("Cache-Control", "no-cache")
                        .build()

                val response = client.newCall(request).execute()
                if (!response.isSuccessful) return@withContext emptyList()

                val body = response.body?.string() ?: return@withContext emptyList()
                val photos = gson.fromJson(body, List::class.java) as? List<*> ?: return@withContext emptyList()
                photos.filterIsInstance<Map<*, *>>().mapNotNull(::parsePhoto)
            } catch (e: Exception) {
                e.printStackTrace()
                emptyList()
            }
        }

    private fun parsePhoto(item: Map<*, *>): WallpaperInfo? {
        val id = item["id"] as? String ?: return null
        val width = (item["width"] as? Number)?.toInt() ?: 0
        val height = (item["height"] as? Number)?.toInt() ?: 0

        // Only select portrait (or square) photos for mobile wallpaper, identical to daily-unsplash.js
        if (height < width) return null

        val urls = item["urls"] as? Map<*, *>
        val rawUrl = urls?.get("raw") as? String ?: return null
        val fullUrl = urls?.get("full") as? String ?: rawUrl

        val user = item["user"] as? Map<*, *>
        val userName = user?.get("name") as? String ?: ""
        val userUsername = user?.get("username") as? String ?: ""
        val userLinks = user?.get("links") as? Map<*, *>
        val userHtml = userLinks?.get("html") as? String ?: ""

        val links = item["links"] as? Map<*, *>
        val photoHtml = links?.get("html") as? String ?: ""

        val mobileUrl = "$rawUrl&w=1080&q=90"

        return WallpaperInfo(
            id = id,
            url = mobileUrl,
            urlMobile = mobileUrl,
            urlFull = fullUrl,
            authorName = userName,
            authorUsername = userUsername,
            authorLink = "$userHtml?utm_source=Glance&utm_medium=referral",
            photoLink = "$photoHtml?utm_source=Glance&utm_medium=referral",
            updatedAt = "",
        )
    }

    suspend fun stageWallpapers(picks: List<WallpaperInfo>): Boolean =
        updateStagedQueue { queue ->
            val now = java.time.Instant.now().toString()
            queue +
                picks
                    .filter { pick -> queue.none { it.id == pick.id } }
                    .distinctBy { it.id }
                    .map { it.copy(updatedAt = it.updatedAt.ifBlank { now }) }
        }

    suspend fun clearStagedQueue(): Boolean = updateStagedQueue { emptyList() }

    private fun githubToken(): String? =
        (settingsRepository.getGitHubWorkflowToken() ?: settingsRepository.getGitHubToken())
            ?.takeIf { it.isNotBlank() }

    private fun stagedFileRequest(token: String): Request.Builder =
        Request.Builder()
            .url(STAGED_API_URL)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github.v3+json")

    private fun readStagedFile(token: String): Pair<String?, List<WallpaperInfo>>? {
        val request = stagedFileRequest(token).header("Cache-Control", "no-cache").build()
        return client.newCall(request).execute().use { response ->
            if (response.code == 404) return null to emptyList()
            if (!response.isSuccessful) return null
            val map = gson.fromJson(response.body?.string(), Map::class.java) as? Map<*, *> ?: return null
            val sha = map["sha"] as? String
            val encoded = (map["content"] as? String)?.filterNot { it.isWhitespace() }
            if (encoded.isNullOrEmpty()) return sha to emptyList()
            val decoded = String(Base64.getDecoder().decode(encoded), Charsets.UTF_8)
            val rawMap = gson.fromJson(decoded, Map::class.java) as? Map<*, *> ?: return null
            sha to parseStagedQueue(rawMap)
        }
    }

    private suspend fun updateStagedQueue(transform: (List<WallpaperInfo>) -> List<WallpaperInfo>): Boolean =
        withContext(Dispatchers.IO) {
            val token = githubToken() ?: return@withContext false

            try {
                val (currentSha, currentQueue) = readStagedFile(token) ?: return@withContext false

                val updatedQueue = transform(currentQueue)
                if (updatedQueue == currentQueue) return@withContext true

                val payloadMap: Map<String, Any> =
                    if (updatedQueue.isEmpty()) {
                        emptyMap()
                    } else {
                        mapOf(
                            "mobile" to updatedQueue.first().toStagedPayload(),
                            "queue" to updatedQueue.map { it.toStagedPayload() },
                        )
                    }

                val base64Content = Base64.getEncoder().encodeToString(gson.toJson(payloadMap).toByteArray(Charsets.UTF_8))

                val commitMessage =
                    if (updatedQueue.isEmpty()) {
                        "chore: clear staged wallpaper queue"
                    } else {
                        "chore: stage mobile wallpaper (${updatedQueue.last().id}) in queue"
                    }

                val putBodyMap =
                    mutableMapOf<String, Any>(
                        "message" to commitMessage,
                        "content" to base64Content,
                    ).apply {
                        currentSha?.let { put("sha", it) }
                    }

                val putRequest =
                    stagedFileRequest(token)
                        .put(gson.toJson(putBodyMap).toRequestBody("application/json".toMediaType()))
                        .build()

                client.newCall(putRequest).execute().use { it.isSuccessful }
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }

    private fun WallpaperInfo.toStagedPayload(): Map<String, Any> =
        mapOf(
            "id" to id,
            "url" to urlMobile,
            "url_full" to urlFull,
            "author" to
                mapOf(
                    "name" to authorName,
                    "username" to authorUsername,
                    "link" to authorLink,
                ),
            "link" to photoLink,
            "updatedAt" to updatedAt,
        )
}

private const val STAGED_API_URL =
    "https://api.github.com/repos/sameerasw/sameerasw.com/contents/public/unsplash-next.json"
