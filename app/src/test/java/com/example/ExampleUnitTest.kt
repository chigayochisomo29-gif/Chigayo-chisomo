package com.example

import com.example.data.model.AudioModEffect
import com.example.data.model.PayoutDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
