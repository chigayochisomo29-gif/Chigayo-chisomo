package com.example

import com.example.data.model.AudioModEffect
import com.example.data.model.AudioStorageValidator
import com.example.data.model.PayoutDestination
import com.example.data.model.StorageObjectRecord
import com.example.data.paychangu.PayChanguOperator
import com.example.data.paychangu.PayChanguOperatorMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testMobileMoneyFeeCalculation() {
        // Fee is 1.5% capped between MK 50 and MK 1,500
        fun calculateFee(amount: Double): Double {
            return (amount * 0.015).coerceIn(50.0, 1500.0)
        }

        // Below minimum threshold -> clamped to 50
        assertEquals(50.0, calculateFee(1000.0), 0.001)

        // Mid-range -> exact 1.5%
        assertEquals(150.0, calculateFee(10000.0), 0.001)

        // Above max ceiling -> clamped to 1500
        assertEquals(1500.0, calculateFee(200000.0), 0.001)
    }

    @Test
    fun testOperatorPrefixValidation() {
        fun isValidMalawiMobileNumber(provider: PayoutDestination, phone: String): Boolean {
            val clean = phone.replace(" ", "").removePrefix("+265").removePrefix("265")
            val national = if (clean.startsWith("0")) clean else "0$clean"
            return when (provider) {
                PayoutDestination.AIRTEL_MONEY -> national.length == 10 && (national.startsWith("099") || national.startsWith("098"))
                PayoutDestination.TNM_MPAMBA -> national.length == 10 && (national.startsWith("088") || national.startsWith("031"))
            }
        }

        assertTrue(isValidMalawiMobileNumber(PayoutDestination.AIRTEL_MONEY, "0990832409"))
        assertTrue(isValidMalawiMobileNumber(PayoutDestination.AIRTEL_MONEY, "+265981234567"))
        assertFalse(isValidMalawiMobileNumber(PayoutDestination.AIRTEL_MONEY, "0888817296"))

        assertTrue(isValidMalawiMobileNumber(PayoutDestination.TNM_MPAMBA, "0888817296"))
        assertTrue(isValidMalawiMobileNumber(PayoutDestination.TNM_MPAMBA, "+265311234567"))
        assertFalse(isValidMalawiMobileNumber(PayoutDestination.TNM_MPAMBA, "0990832409"))
    }

    @Test
    fun testAudioModParameters() {
        assertEquals(1.0f, AudioModEffect.NORMAL.speed, 0.01f)
        assertEquals(1.0f, AudioModEffect.NORMAL.pitch, 0.01f)

        assertEquals(0.85f, AudioModEffect.SLOWED.speed, 0.01f)
        assertEquals(0.85f, AudioModEffect.SLOWED.pitch, 0.01f)

        assertEquals(1.25f, AudioModEffect.SPED_UP.speed, 0.01f)
        assertEquals(1.15f, AudioModEffect.SPED_UP.pitch, 0.01f)

        assertEquals(1.35f, AudioModEffect.NIGHTCORE.speed, 0.01f)
        assertEquals(1.30f, AudioModEffect.NIGHTCORE.pitch, 0.01f)
    }

    @Test
    fun testSelfFollowGuard() {
        fun canFollow(currentUserId: String?, artistId: String, currentArtistProfileId: String?): Boolean {
            if (currentUserId == null) return false
            if (currentUserId == artistId) return false
            if (currentArtistProfileId != null && currentArtistProfileId == artistId) return false
            return true
        }

        // Cannot follow self by user ID
        assertFalse(canFollow("artist_1", "artist_1", "artist_1"))
        // Cannot follow own artist profile
        assertFalse(canFollow("user_admin", "artist_profile_admin", "artist_profile_admin"))
        // Normal user can follow artist
        assertTrue(canFollow("listener_42", "artist_eli_njuchi", null))
    }

    @Test
    fun testAudioStorageFormatValidationAndPaths() {
        assertEquals("mp3", AudioStorageValidator.resolveAudioExtension("track_demo.MP3"))
        assertEquals("m4a", AudioStorageValidator.resolveAudioExtension("audio/mp4"))
        assertEquals("wav", AudioStorageValidator.resolveAudioExtension("audio/wav"))
        assertEquals("flac", AudioStorageValidator.resolveAudioExtension("master.flac"))
        assertNull(AudioStorageValidator.resolveAudioExtension("document.pdf"))
        assertNull(AudioStorageValidator.resolveAudioExtension("video/mp4"))

        val audioPath = AudioStorageValidator.buildAudioObjectPath("artist/malawi 1", "s_upl_99", "mp3")
        assertEquals("artist_malawi_1/s_upl_99.mp3", audioPath)

        val artPath = AudioStorageValidator.buildArtworkObjectPath("artist_01", "s_upl_99", "png")
        assertEquals("artist_01/s_upl_99_cover.png", artPath)

        val avatarPath = AudioStorageValidator.buildProfileImageObjectPath("usr_1", "avatar", 12345L, "jpg")
        assertEquals("usr_1/avatar_12345.jpg", avatarPath)
    }

    @Test
    fun testBundledTrackBoundaryAndSafeOrphanFiltering() {
        // Bundled tracks exist only for s_01..s_11 — user uploads must never resolve to bundled fallback
        assertTrue(AudioStorageValidator.isBundledCatalogTrackId("s_01"))
        assertTrue(AudioStorageValidator.isBundledCatalogTrackId("s_11"))
        assertFalse(AudioStorageValidator.isBundledCatalogTrackId("s_12"))
        assertFalse(AudioStorageValidator.isBundledCatalogTrackId("s_upl_1730000"))

        val remote = listOf(
            StorageObjectRecord("music", "a_01/s_01.mp3", 4_000_000L),
            StorageObjectRecord("artwork", "a_01/s_01_cover.jpg", 250_000L),
            StorageObjectRecord("private-uploads", "a_02/s_pending.mp3", 3_500_000L),
            StorageObjectRecord("music", "a_01/abandoned_old.mp3", 5_000_000L)
        )
        val referenced = setOf(
            "music/a_01/s_01.mp3",
            "artwork/a_01/s_01_cover.jpg",
            "private-uploads/a_02/s_pending.mp3"
        )
        val orphans = AudioStorageValidator.filterSafeOrphans(remote, referenced)
        assertEquals(1, orphans.size)
        assertEquals("music/a_01/abandoned_old.mp3", orphans.first().fullKey)

        // Monthly cost estimation: free within 1 GB quota, ~$0.021/GB above quota
        assertEquals(0.0, AudioStorageValidator.calculateMonthlyCostUsd(500L * 1024L * 1024L), 0.0001)
        val twoGb = 2L * 1024L * 1024L * 1024L
        assertEquals(0.021, AudioStorageValidator.calculateMonthlyCostUsd(twoGb), 0.0001)
    }

    @Test
    fun testPayChanguOperatorMatcherAndPhoneFormatting() {
        assertEquals("0990832409", PayChanguOperatorMatcher.formatMalawiPhone("0990832409"))
        assertEquals("0888817296", PayChanguOperatorMatcher.formatMalawiPhone("+265 888-817-296"))
        assertEquals("0981234567", PayChanguOperatorMatcher.formatMalawiPhone("265981234567"))
        assertEquals("0991234567", PayChanguOperatorMatcher.formatMalawiPhone("991234567"))

        val operators = listOf(
            PayChanguOperator(refId = "20be6c20-adb2-4788-bd45-2e6b05f11234", name = "Airtel Money", shortCode = "airtel"),
            PayChanguOperator(refId = "27494cb5-ba9e-437f-a114-4e7a7686bcea", name = "TNM Mpamba", shortCode = "tnm")
        )
        assertEquals(
            "20be6c20-adb2-4788-bd45-2e6b05f11234",
            PayChanguOperatorMatcher.matchOperatorRefId(operators, PayoutDestination.AIRTEL_MONEY)
        )
        assertEquals(
            "27494cb5-ba9e-437f-a114-4e7a7686bcea",
            PayChanguOperatorMatcher.matchOperatorRefId(operators, PayoutDestination.TNM_MPAMBA)
        )
        assertNull(
            PayChanguOperatorMatcher.matchOperatorRefId(emptyList(), PayoutDestination.AIRTEL_MONEY)
        )
    }
}
