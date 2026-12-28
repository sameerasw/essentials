package com.sameerasw.essentials.domain

import com.google.gson.Gson
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.ActionGsonAdapter
import com.sameerasw.essentials.domain.diy.ActionRegistry
import com.sameerasw.essentials.domain.diy.NotificationContentFilter
import com.sameerasw.essentials.domain.diy.Trigger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationTriggerTest {
    private val chat = "com.example.chat"

    @Test
    fun appOnlyMatchesAnyContentFromThatApp() {
        val trigger = Trigger.NotificationReceived(packageName = chat)
        assertTrue(trigger.matches(chat, "Alex", "hey"))
        assertFalse(trigger.matches("com.example.mail", "Alex", "hey"))
    }

    @Test
    fun multipleAppsMatchAnySelectedApp() {
        val mail = "com.example.mail"
        val trigger =
            Trigger.NotificationReceived(
                packageNames = listOf(chat, mail),
                appNames = listOf("Chat", "Mail"),
                contentFilters = setOf(NotificationContentFilter.EMOJI),
            )
        assertTrue(trigger.isConfigured)
        assertEquals(listOf(chat, mail), trigger.activePackageNames)
        assertTrue(trigger.matches(chat, "Alex", "Hey 😊"))
        assertTrue(trigger.matches(mail, "Promo", "Sale 🔥"))
        assertFalse(trigger.matches(chat, "Alex", "Plain text"))
        assertFalse(trigger.matches("com.example.other", "Other", "Hey 😊"))
    }

    @Test
    fun appSummaryShowsTwoAppsAndCountsTheRest() {
        val summarize = Trigger.NotificationReceived.Companion::summarizeApps
        assertEquals(null, summarize(emptyList(), emptyList()))
        assertEquals("Chat", Trigger.NotificationReceived(packageName = chat, appName = "Chat").appSummary)
        assertEquals("A, B", summarize(listOf("a", "b"), listOf("A", "B")))
        assertEquals("A, B +2", summarize(listOf("a", "b", "c", "d"), listOf("A", "B", "C", "D")))
        assertEquals("a, b", summarize(listOf("a", "b"), listOf("A")))
    }

    @Test
    fun textMatchesTitleOrBodyIgnoringCase() {
        val trigger = Trigger.NotificationReceived(textContains = "code")
        assertTrue(trigger.matches("any.app", "Your CODE", ""))
        assertTrue(trigger.matches("any.app", "Bank", "Verification code: 1234"))
        assertFalse(trigger.matches("any.app", "Bank", "Payment received"))
    }

    @Test
    fun appAndTextMustBothMatch() {
        val trigger = Trigger.NotificationReceived(packageName = chat, textContains = "urgent")
        assertTrue(trigger.matches(chat, "Boss", "Urgent: call me"))
        assertFalse(trigger.matches(chat, "Boss", "lunch?"))
        assertFalse(trigger.matches("com.example.mail", "Boss", "urgent"))
    }

    @Test
    fun emojiFilterMatchesVariousEmojisWithoutFalsePositives() {
        val trigger = Trigger.NotificationReceived(contentFilters = setOf(NotificationContentFilter.EMOJI))
        assertTrue(trigger.matches(chat, "Alex", "See you soon! 😊"))
        assertTrue(trigger.matches(chat, "Alex", "Love it ❤️"))
        assertTrue(trigger.matches(chat, "Alex", "1️⃣ first place"))
        assertTrue(trigger.matches(chat, "Alex", "🇺🇸"))
        assertTrue(trigger.matches(chat, "Status", "🟢 Online"))
        assertTrue(trigger.matches(chat, "Done ✅", ""))
        assertFalse(trigger.matches(chat, "Alex", "Order #12345 for $9.99"))
        assertFalse(trigger.matches(chat, "Alex", "Plain text message"))
    }

    @Test
    fun numberFilterMatchesDigitsInTitleBodyOrExpandedText() {
        val trigger = Trigger.NotificationReceived(contentFilters = setOf(NotificationContentFilter.NUMBER))
        assertTrue(trigger.matches(chat, "Alex", "Be there in 5 mins"))
        assertTrue(trigger.matches(chat, "Room 402", "Meeting"))
        assertTrue(trigger.matches(chat, "Summary", "Tap to view", "Item 2 arrived"))
        assertFalse(trigger.matches(chat, "Alex", "No digits here"))
    }

    @Test
    fun otpFilterMatchesVerificationCodes() {
        val trigger = Trigger.NotificationReceived(contentFilters = setOf(NotificationContentFilter.OTP))
        assertTrue(trigger.matches(chat, "Bank", "Your verification code is 482910"))
        assertTrue(trigger.matches(chat, "Verification code", "482910"))
        assertFalse(trigger.matches(chat, "Bank", "You spent $48.99"))
        assertFalse(trigger.matches(chat, "Calendar", "Meeting at 12:30"))
    }

    @Test
    fun linkEmailAndPhoneFiltersMatchExpectedPatterns() {
        val linkTrigger = Trigger.NotificationReceived(contentFilters = setOf(NotificationContentFilter.LINK))
        assertTrue(linkTrigger.matches(chat, "Alex", "Check https://example.com/a"))
        assertTrue(linkTrigger.matches(chat, "Alex", "Visit www.example.com"))
        assertFalse(linkTrigger.matches(chat, "Alex", "Meet at 3.30pm"))

        val emailTrigger = Trigger.NotificationReceived(contentFilters = setOf(NotificationContentFilter.EMAIL))
        assertTrue(emailTrigger.matches(chat, "Alex", "Send to alice@example.com"))
        assertFalse(emailTrigger.matches(chat, "Alex", "Hey @alice"))

        val phoneTrigger = Trigger.NotificationReceived(contentFilters = setOf(NotificationContentFilter.PHONE))
        assertTrue(phoneTrigger.matches(chat, "Alex", "Call +1 555-123-4567"))
        assertTrue(phoneTrigger.matches(chat, "Alex", "Reached (555) 123-4567"))
        assertTrue(phoneTrigger.matches(chat, "Alex", "Dial 555-1234"))
        assertFalse(phoneTrigger.matches(chat, "Alex", "Code 123456"))
        assertFalse(phoneTrigger.matches(chat, "Calendar", "Date 2026-12-22"))
        assertTrue(phoneTrigger.matches(chat, "Alex", "+94 77 123 4567"))
        assertTrue(phoneTrigger.matches(chat, "Alex", "+15551234567"))
        assertTrue(phoneTrigger.matches(chat, "Alex", "Call 0771234567."))
        assertTrue(phoneTrigger.matches(chat, "Alex", "077 123 4567"))
        assertTrue(phoneTrigger.matches(chat, "Alex", "011-2345678"))
        assertTrue(phoneTrigger.matches(chat, "Alex", "020 7946 0958"))
        assertTrue(phoneTrigger.matches(chat, "Alex", "01 23 45 67 89"))
        assertTrue(phoneTrigger.matches(chat, "Alex", "1-800-555-1234"))
        assertFalse(phoneTrigger.matches(chat, "Alex", "Your OTP is 48291374"))
        assertFalse(phoneTrigger.matches(chat, "Alex", "Order 48291374 shipped"))
        assertFalse(phoneTrigger.matches(chat, "Alex", "Meeting 2026-12-23 14:30"))
        assertFalse(phoneTrigger.matches(chat, "Alex", "Due 23-12-2026"))
        assertFalse(phoneTrigger.matches(chat, "Alex", "Server 192.168.100.1 down"))
        assertFalse(phoneTrigger.matches(chat, "Alex", "Balance 1 250 000"))
        assertFalse(phoneTrigger.matches(chat, "Alex", "You earned +50 points"))
    }

    @Test
    fun currencyMentionHashtagAndAllCapsFiltersMatchExpectedPatterns() {
        val currencyTrigger = Trigger.NotificationReceived(contentFilters = setOf(NotificationContentFilter.CURRENCY))
        assertTrue(currencyTrigger.matches(chat, "Bank", "Spent $12.50"))
        assertTrue(currencyTrigger.matches(chat, "Bank", "Total €40"))
        assertTrue(currencyTrigger.matches(chat, "Bank", "₹500 received"))
        assertFalse(currencyTrigger.matches(chat, "Bank", "Hello world"))

        val mentionTrigger = Trigger.NotificationReceived(contentFilters = setOf(NotificationContentFilter.MENTION))
        assertTrue(mentionTrigger.matches(chat, "Group", "Hey @alex check this"))
        assertTrue(mentionTrigger.matches(chat, "Group", "@everyone meeting"))
        assertFalse(mentionTrigger.matches(chat, "Mail", "Contact alex@example.com"))

        val hashtagTrigger = Trigger.NotificationReceived(contentFilters = setOf(NotificationContentFilter.HASHTAG))
        assertTrue(hashtagTrigger.matches(chat, "Social", "Tagged #urgent"))
        assertFalse(hashtagTrigger.matches(chat, "Social", "https://example.com#section"))

        val capsTrigger = Trigger.NotificationReceived(contentFilters = setOf(NotificationContentFilter.ALL_CAPS))
        assertTrue(capsTrigger.matches(chat, "Alert", "URGENT: server down"))
        assertTrue(capsTrigger.matches(chat, "Alert", "SOS help"))
        assertFalse(capsTrigger.matches(chat, "Alex", "I am OK"))
        assertFalse(capsTrigger.matches(chat, "Alex", "Hello World"))
    }

    @Test
    fun multipleContentFiltersMatchWhenAnyMatches() {
        val trigger =
            Trigger.NotificationReceived(
                contentFilters = setOf(NotificationContentFilter.EMOJI, NotificationContentFilter.NUMBER),
            )
        assertTrue(trigger.matches(chat, "Alex", "Party tonight 🎉"))
        assertTrue(trigger.matches(chat, "Alex", "Call at 8"))
        assertFalse(trigger.matches(chat, "Alex", "See you later"))
    }

    @Test
    fun contentFiltersCombineWithAppAndTextContains() {
        val trigger =
            Trigger.NotificationReceived(
                packageName = chat,
                textContains = "order",
                contentFilters = setOf(NotificationContentFilter.NUMBER, NotificationContentFilter.CURRENCY),
            )
        assertTrue(trigger.matches(chat, "Shop", "Order #42 shipped"))
        assertTrue(trigger.matches(chat, "Shop", "Order total $19"))
        assertFalse(trigger.matches(chat, "Shop", "Order shipped"))
        assertFalse(trigger.matches(chat, "Shop", "Total $19"))
        assertFalse(trigger.matches("com.example.mail", "Shop", "Order #42"))
    }

    @Test
    fun isConfiguredAndLegacyJsonDeserialization() {
        assertFalse(Trigger.NotificationReceived().isConfigured)
        assertTrue(Trigger.NotificationReceived(contentFilters = setOf(NotificationContentFilter.EMOJI)).isConfigured)

        val legacyJson = """{"packageName":"com.example.chat","appName":"Chat","textContains":"hi"}"""
        val legacy = Gson().fromJson(legacyJson, Trigger.NotificationReceived::class.java)
        assertTrue(legacy.activeContentFilters.isEmpty())
        assertTrue(legacy.matches(chat, "Alex", "hi"))

        val unknownFilterJson = """{"contentFilters":["EMOJI","UNKNOWN_FUTURE_FILTER"]}"""
        val withUnknown = Gson().fromJson(unknownFilterJson, Trigger.NotificationReceived::class.java)
        assertEquals(setOf(NotificationContentFilter.EMOJI), withUnknown.activeContentFilters)
        assertTrue(withUnknown.matches(chat, "Alex", "🔥"))
    }

    @Test
    fun waitKeepsItsDurationThroughJson() {
        val actions = listOf(Action.Wait(seconds = 30), Action.TurnOnCaffeinate, Action.DismissTriggerNotification)
        assertEquals(actions, ActionGsonAdapter.listFromJson(ActionGsonAdapter.listToJson(actions)))
    }

    @Test
    fun dismissNotificationActionOnlyShownForNotificationTriggers() {
        val defaultActions = ActionRegistry.getCategories(sdkInt = 35).flatMap { it.actions }
        assertFalse(Action.DismissTriggerNotification in defaultActions)

        val notifTriggerActions =
            ActionRegistry.getCategories(sdkInt = 35, includeNotificationTriggerActions = true).flatMap { it.actions }
        assertTrue(Action.DismissTriggerNotification in notifTriggerActions)
    }
}
