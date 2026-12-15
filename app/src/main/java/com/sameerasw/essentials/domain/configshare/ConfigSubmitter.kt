package com.sameerasw.essentials.domain.configshare

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.graphics.scale
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Base64
import java.util.zip.GZIPOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

sealed interface ConfigSubmitResult {
    data class Success(val issueUrl: String) : ConfigSubmitResult

    data object SignedOut : ConfigSubmitResult

    data object Failed : ConfigSubmitResult
}

object ConfigSubmitter {
    const val MAX_TITLE = 60
    const val MAX_DESCRIPTION = 500
    private const val ISSUES_URL = "https://api.github.com/repos/sameerasw/essentials-configs/issues"
    private const val NO_RESPONSE = "_No response_"

    // GitHub allows 65536 characters in an issue
    private const val MAX_BODY = 65_000

    // Longest side and WebP quality, best first
    private val imageSteps = listOf(1440 to 75, 1080 to 70, 1080 to 50, 900 to 45, 720 to 40, 540 to 35)

    private val client by lazy { OkHttpClient() }

    suspend fun submit(
        context: Context,
        token: String,
        title: String,
        description: String,
        configText: String,
        screenshot: Uri?,
        updateId: String? = null,
    ): ConfigSubmitResult =
        withContext(Dispatchers.IO) {
            try {
                val config = embed(JsonParser.parseString(configText).toString().toByteArray())
                val withoutImage = issueBody(title, description, config, null, updateId)
                val image =
                    screenshot?.let {
                        // Base64 takes 4 characters for every 3 bytes
                        val maxBytes = (MAX_BODY - withoutImage.length - 300) * 3 / 4
                        encodeImage(context, it, maxBytes) ?: return@withContext ConfigSubmitResult.Failed
                    }
                val payload =
                    JsonObject().apply {
                        addProperty("title", "[Config]: ${singleLine(title)}")
                        addProperty("body", image?.let { issueBody(title, description, config, embed(it), updateId) } ?: withoutImage)
                    }
                val request =
                    Request
                        .Builder()
                        .url(ISSUES_URL)
                        .header("Accept", "application/vnd.github+json")
                        .header("Authorization", "Bearer $token")
                        .post(payload.toString().toRequestBody("application/json".toMediaType()))
                        .build()
                client.newCall(request).execute().use { response ->
                    when {
                        response.code == 401 -> ConfigSubmitResult.SignedOut
                        !response.isSuccessful -> ConfigSubmitResult.Failed
                        else -> {
                            val issue = Gson().fromJson(response.body?.string(), JsonObject::class.java)
                            ConfigSubmitResult.Success(issue.get("html_url").asString)
                        }
                    }
                }
            } catch (e: IOException) {
                ConfigSubmitResult.Failed
            } catch (e: RuntimeException) {
                ConfigSubmitResult.Failed
            }
        }

    internal fun issueBody(
        title: String,
        description: String,
        config: String,
        image: String?,
        updateId: String? = null,
    ): String =
        listOfNotNull(
            "### Title",
            singleLine(title),
            updateId?.let { "### Updates config\n\n$it" },
            "### Description",
            singleLine(description).ifEmpty { NO_RESPONSE },
            "### Config file",
            "Included by the app.",
            config,
            "### Preview",
            image?.let { "Included by the app. To use a GIF instead, attach it here.\n\n$it" } ?: NO_RESPONSE,
        ).joinToString("\n\n")

    internal fun embed(data: ByteArray): String {
        val packed = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(data) } }.toByteArray()
        return "<!-- essentials1:${Base64.getUrlEncoder().withoutPadding().encodeToString(packed)} -->"
    }

    private fun singleLine(text: String): String = text.trim().replace(Regex("\\s+"), " ")

    private fun encodeImage(
        context: Context,
        uri: Uri,
        maxBytes: Int,
    ): ByteArray? {
        val source = decodeImage(context, uri) ?: return null
        val format =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
        return imageSteps.firstNotNullOfOrNull { (side, quality) ->
            val ratio = minOf(1f, side.toFloat() / max(source.width, source.height))
            val scaled =
                source.scale(
                    (source.width * ratio).roundToInt().coerceAtLeast(1),
                    (source.height * ratio).roundToInt().coerceAtLeast(1),
                )
            val out = ByteArrayOutputStream()
            scaled.compress(format, quality, out)
            out.toByteArray().takeIf { it.size <= maxBytes }
        }
    }

    private fun decodeImage(
        context: Context,
        uri: Uri,
    ): Bitmap? {
        val maxSide = imageSteps.first().first
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(max(1, max(info.size.width, info.size.height) / maxSide))
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val options =
            BitmapFactory.Options().apply {
                inSampleSize = max(1, max(bounds.outWidth, bounds.outHeight) / maxSide)
            }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }
}
