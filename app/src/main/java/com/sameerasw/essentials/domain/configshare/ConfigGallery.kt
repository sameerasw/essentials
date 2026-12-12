package com.sameerasw.essentials.domain.configshare

import androidx.core.net.toUri
import com.sameerasw.essentials.domain.deeplink.DeepLinks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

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

    suspend fun fetch(id: String): String? {
        if (!isValidId(id)) return null
        return withContext(Dispatchers.IO) {
            val url = URL("$WEB_URL/data/$id.json")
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
