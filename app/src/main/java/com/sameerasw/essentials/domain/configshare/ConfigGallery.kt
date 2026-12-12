package com.sameerasw.essentials.domain.configshare

import com.sameerasw.essentials.domain.deeplink.DeepLinks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object ConfigGallery {
    const val SUBMIT_URL = "https://github.com/sameerasw/essentials-configs/issues/new?template=submit-config.yml"
    private const val MAX_ID_LENGTH = 64
    private const val TIMEOUT_MS = 15_000
    private val idPattern = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")

    fun isValidId(id: String): Boolean = id.length <= MAX_ID_LENGTH && idPattern.matches(id)

    suspend fun fetch(id: String): String? {
        if (!isValidId(id)) return null
        return withContext(Dispatchers.IO) {
            val url = URL("https://${DeepLinks.WEB_HOST}/essentials/configs/data/$id.json")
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
