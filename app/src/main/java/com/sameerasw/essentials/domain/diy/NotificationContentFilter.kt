/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: NotificationContentFilter.kt
 * Description: Content-type filters for DIY NotificationReceived triggers.
 */

package com.sameerasw.essentials.domain.diy

import androidx.annotation.Keep
import androidx.annotation.StringRes
import com.sameerasw.essentials.R
import com.sameerasw.island.plugins.notifications.OtpExtractor

@Keep
enum class NotificationContentFilter(
    @StringRes val labelRes: Int,
) {
    EMOJI(R.string.diy_notification_filter_emoji),
    NUMBER(R.string.diy_notification_filter_number),
    OTP(R.string.diy_notification_filter_otp),
    LINK(R.string.diy_notification_filter_link),
    EMAIL(R.string.diy_notification_filter_email),
    PHONE(R.string.diy_notification_filter_phone),
    CURRENCY(R.string.diy_notification_filter_currency),
    MENTION(R.string.diy_notification_filter_mention),
    HASHTAG(R.string.diy_notification_filter_hashtag),
    ALL_CAPS(R.string.diy_notification_filter_all_caps),
    ;

    fun matches(text: String): Boolean {
        if (text.isBlank()) return false
        return when (this) {
            EMOJI -> containsEmoji(text)
            NUMBER -> text.any { it.isDigit() }
            OTP -> OtpExtractor.extract(text) != null
            LINK -> LINK_REGEX.containsMatchIn(text)
            EMAIL -> EMAIL_REGEX.containsMatchIn(text)
            PHONE -> containsPhoneNumber(text)
            CURRENCY -> containsCurrencySymbol(text)
            MENTION -> MENTION_REGEX.containsMatchIn(text)
            HASHTAG -> HASHTAG_REGEX.containsMatchIn(text)
            ALL_CAPS -> ALL_CAPS_REGEX.containsMatchIn(text)
        }
    }

    companion object {
        private val LINK_REGEX = Regex("""(?i)\b(?:https?://|www\.)\S+""")
        private val EMAIL_REGEX = Regex("""(?i)\b[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}\b""")
        private val PHONE_CANDIDATE_REGEX =
            Regex(
                """(?<![\w+]|\d[.,:/-])(?:""" +
                    """\+\d{1,3}(?:[ .-]?\(\d{1,4}\))?(?:[ .-]?\d{1,12}){1,5}|""" +
                    """\(\d{2,4}\)[ .-]?\d{3,4}[ .-]?\d{3,4}|""" +
                    """(?:1[ .-])?\d{3}([ .-])\d{3}\1\d{4}|""" +
                    """0\d([ .-])\d{2}(?:\2\d{2}){3}|""" +
                    """0\d{2,4}[ -]\d{3,4}[ -]?\d{3,4}|""" +
                    """0\d{9}|""" +
                    """\d{3}-\d{4}""" +
                    """)(?!\w|[.,:/-]\d)""",
            )
        private val MENTION_REGEX = Regex("""(?<![A-Za-z0-9._%+-])@[A-Za-z0-9_][A-Za-z0-9_.-]{0,31}\b""")
        private val HASHTAG_REGEX = Regex("""(?<![A-Za-z0-9_])#[A-Za-z0-9_]+\b""")
        private val ALL_CAPS_REGEX = Regex("""(?<![\p{L}\p{N}])\p{Lu}{3,}(?![\p{L}\p{N}])""")

        private fun containsPhoneNumber(text: String): Boolean =
            PHONE_CANDIDATE_REGEX.findAll(text).any { match -> match.value.count { it.isDigit() } in 7..15 }

        private fun containsCurrencySymbol(text: String): Boolean {
            var i = 0
            while (i < text.length) {
                val cp = text.codePointAt(i)
                if (Character.getType(cp) == Character.CURRENCY_SYMBOL.toInt()) return true
                i += Character.charCount(cp)
            }
            return false
        }

        private fun containsEmoji(text: String): Boolean {
            var i = 0
            while (i < text.length) {
                val cp = text.codePointAt(i)
                if (isEmojiCodePoint(cp)) return true
                i += Character.charCount(cp)
            }
            return false
        }

        private fun isEmojiCodePoint(cp: Int): Boolean =
            cp in 0x1F600..0x1F64F || // Emoticons
                cp in 0x1F300..0x1F5FF || // Misc Symbols & Pictographs
                cp in 0x1F680..0x1F6FF || // Transport & Map Symbols
                cp in 0x1F7E0..0x1F7EB || // Colored Geometric Shapes (e.g. 🟢, 🟧)
                cp == 0x1F7F0 || // Heavy Equals Sign
                cp in 0x1F900..0x1F9FF || // Supplemental Symbols & Pictographs
                cp in 0x1FA70..0x1FAFF || // Symbols & Pictographs Extended-A
                cp in 0x1F1E6..0x1F1FF || // Regional Indicator Symbols (Flags)
                cp in 0x2600..0x26FF || // Misc Symbols
                cp in 0x2700..0x27BF || // Dingbats
                cp == 0x20E3 || // Combining Enclosing Keycap
                cp == 0xFE0F || // Variation Selector-16 (Emoji presentation)
                cp in 0x231A..0x231B ||
                cp in 0x23E9..0x23F3 ||
                cp in 0x23F8..0x23FA ||
                cp == 0x2B50 ||
                cp == 0x2B55 ||
                cp == 0x1F004 ||
                cp == 0x1F0CF ||
                cp in 0x1F170..0x1F171 ||
                cp in 0x1F17E..0x1F17F ||
                cp == 0x1F18E ||
                cp in 0x1F191..0x1F19A
    }
}
