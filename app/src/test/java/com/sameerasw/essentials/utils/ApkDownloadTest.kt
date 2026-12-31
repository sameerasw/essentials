package com.sameerasw.essentials.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkDownloadTest {
    @Test
    fun acceptsTrustedHttpsDownloadUrls() {
        assertTrue(ApkDownload.isSafeDownloadUrl("https://github.com/sameerasw/essentials/releases/download/v23.3/app-release.apk"))
        assertTrue(ApkDownload.isSafeDownloadUrl("https://objects.githubusercontent.com/some/path.apk"))
        assertTrue(ApkDownload.isSafeDownloadUrl("https://release-assets.githubusercontent.com/some/path.apk"))
        assertTrue(ApkDownload.isSafeDownloadUrl("https://sameerasw.com/essentials/app-release.apk"))
        assertTrue(ApkDownload.isSafeDownloadUrl("https://cdn.sameerasw.com/app-release.apk"))
    }

    @Test
    fun rejectsUnsafeOrUntrustedDownloadUrls() {
        assertFalse(ApkDownload.isSafeDownloadUrl("http://github.com/sameerasw/essentials/releases/download/v23.3/app-release.apk"))
        assertFalse(ApkDownload.isSafeDownloadUrl("file:///sdcard/evil.apk"))
        assertFalse(ApkDownload.isSafeDownloadUrl("https://evil.example.com/app-release.apk"))
        assertFalse(ApkDownload.isSafeDownloadUrl("https://sameerasw.com.evil.com/app-release.apk"))
        assertFalse(ApkDownload.isSafeDownloadUrl("not a url"))
    }

    @Test
    fun sanitizesApkNamesAgainstTraversal() {
        assertEquals("essentials-v23.3", ApkDownload.sanitizeApkName("essentials-v23.3"))
        assertEquals("_.._evil", ApkDownload.sanitizeApkName("../../evil"))
        assertFalse(ApkDownload.sanitizeApkName("../../evil").contains("/"))
        assertFalse(ApkDownload.sanitizeApkName("..\\evil").contains("\\"))
        assertEquals("essentials-update", ApkDownload.sanitizeApkName("   "))
        assertEquals("essentials-update", ApkDownload.sanitizeApkName("..."))
    }
}
