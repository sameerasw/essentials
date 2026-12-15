package com.sameerasw.essentials.domain.configshare

import androidx.core.net.toUri
import com.google.gson.JsonParser
import com.sameerasw.essentials.domain.deeplink.DeepLinks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class PublishedConfig(
    val id: String,
    val title: String,
    val description: String,
    val feature: String,
    val appVersionName: String,
    val addedAt: String,
    val previewUrl: String?,
)

object ConfigGallery {
    private const val WEB_URL = "https://${DeepLinks.WEB_HOST}/essentials/configs"
    private const val MAX_ID_LENGTH = 64
    private const val TIMEOUT_MS = 15_000
    private val idPattern = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")

    fun isValidId(id: String): Boolean = id.length <= MAX_ID_LENGTH && idPattern.matches(id)

    fun webUrl(featureId: String): String =
        WEB_URL
            .toUri()
            .buildUpon()
            .appendQueryParameter("feature", featureId)
            .toString()

    suspend fun fetchPublished(
        authorId: Long,
        feature: String,
    ): List<PublishedConfig>? {
        val text = fetchText("$WEB_URL/data/index.json") ?: return null
        return try {
            JsonParser
                .parseString(text)
                .asJsonObject
                .getAsJsonArray("configs")
                .map { it.asJsonObject }
                .filter { it.getAsJsonObject("author").get("id").asLong == authorId && it.get("feature").asString == feature }
                .mapNotNull {
                    val id = it.get("id").asString
                    if (!isValidId(id)) return@mapNotNull null
                    PublishedConfig(
                        id = id,
                        title = it.get("title").asString,
                        description = it.get("description").asString,
                        feature = feature,
                        appVersionName = it.get("appVersionName").asString,
                        addedAt = it.get("addedAt").asString,
                        previewUrl = if (it.get("preview")?.isJsonObject == true) "$WEB_URL/data/$id.webp" else null,
                    )
                }
        } catch (e: RuntimeException) {
            null
        }
    }

    suspend fun fetch(id: String): String? {
        if (!isValidId(id)) return null
        return fetchText("$WEB_URL/data/$id.json")
    }

    private suspend fun fetchText(address: String): String? {
        return withContext(Dispatchers.IO) {
            val url = URL(address)
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    ConfigShareManager.readLimited(connection.inputStream)
                } else {
                    null
                }
            } catch (e: IOException) {
                null
            } finally {
                connection.disconnect()
            }
        }
    }
}
