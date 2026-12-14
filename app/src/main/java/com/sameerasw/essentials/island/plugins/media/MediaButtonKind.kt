package com.sameerasw.essentials.island.plugins.media

import android.media.session.PlaybackState
import com.sameerasw.essentials.R

enum class MediaButtonKind(
    val key: String,
    val titleRes: Int,
    val iconRes: Int,
    private val words: List<String>,
) {
    Shuffle("island_media_button_shuffle", R.string.island_media_button_shuffle_title, R.drawable.rounded_shuffle_24, listOf("shuffle")),
    Repeat("island_media_button_repeat", R.string.island_media_button_repeat_title, R.drawable.rounded_repeat_24, listOf("repeat")),
    Dislike("island_media_button_dislike", R.string.island_media_button_dislike_title, R.drawable.rounded_thumb_down_24, listOf("dislike", "thumbsdown", "thumbs down", "thumb_down", "thumbs_down")),
    Playlist("island_media_button_playlist", R.string.island_media_button_playlist_title, R.drawable.rounded_playlist_add_24, listOf("playlist")),
    Radio("island_media_button_radio", R.string.island_media_button_radio_title, R.drawable.rounded_radio_24, listOf("radio")),
    Other("island_media_show_other_actions", R.string.island_media_show_other_actions_title, R.drawable.rounded_widgets_24, emptyList()),
    ;

    companion object {
        fun of(action: PlaybackState.CustomAction): MediaButtonKind {
            val text = "${action.name} ${action.action}"
            return entries.firstOrNull { kind -> kind.words.any { text.contains(it, true) } } ?: Other
        }
    }
}
