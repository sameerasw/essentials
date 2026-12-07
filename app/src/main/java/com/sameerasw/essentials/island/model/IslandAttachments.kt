package com.sameerasw.essentials.island.model

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

class IslandAttachment(
    val key: String,
    val anchor: String,
    val matchTitle: String?,
    val beat: IslandBeat? = null,
    val movingLights: Boolean = true,
    val content: @Composable (widthPx: Int, settled: Boolean) -> Unit,
) {
    fun matches(title: String?): Boolean {
        val wanted = matchTitle?.normalized() ?: return false
        return wanted.isNotEmpty() && wanted == title?.normalized()
    }

    private fun String.normalized() = trim().lowercase()

    companion object {
        val CORNER = 28.dp
        val SEAM_CORNER = 4.dp
        val SEAM_GAP = 2.dp
    }
}

data class IslandBeat(val periodMs: Float, val offsetMs: Float)

object IslandAttachments {
    private val byOwner = MutableStateFlow<Map<String, List<IslandAttachment>>>(emptyMap())

    val all: StateFlow<Map<String, List<IslandAttachment>>> = byOwner

    fun set(owner: String, attachments: List<IslandAttachment>) {
        byOwner.update { if (attachments.isEmpty()) it - owner else it + (owner to attachments) }
    }

    fun resolve(all: Map<String, List<IslandAttachment>>, anchor: String, title: String?): IslandAttachment? =
        all.values.flatten().filter { it.anchor == anchor }.let { candidates ->
            candidates.firstOrNull { it.matches(title) } ?: candidates.firstOrNull { it.matchTitle == null }
        }
}
