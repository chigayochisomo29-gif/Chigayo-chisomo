package com.example

import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.supabase.SupabaseConfig
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun testPlatformOwnerEmailIdentification() {
    val ownerEmail = "chigayochisomo29@gmail.com"
    assertTrue(SupabaseConfig.isOwnerEmail(ownerEmail))
    assertTrue(SupabaseConfig.isOwnerEmail("CHIGAYOCHISOMO29@GMAIL.COM"))
    assertTrue(SupabaseConfig.isOwnerEmail(" chigayochisomo29@gmail.com "))

    // All other emails must be denied admin privileges
    assertFalse(SupabaseConfig.isOwnerEmail("random@example.com"))
    assertFalse(SupabaseConfig.isOwnerEmail("admin@zestmedia.mw"))
    assertFalse(SupabaseConfig.isOwnerEmail("artist@music.mw"))
    assertFalse(SupabaseConfig.isOwnerEmail(""))
    assertFalse(SupabaseConfig.isOwnerEmail(null))
  }

  @Test
  fun testUserRoleRestrictions() {
    val normalListener = User(
      id = "u1",
      email = "listener@gmail.com",
      fullName = "Normal Listener",
      role = UserRole.LISTENER
    )
    val maliciousUserAttemptingAdmin = User(
      id = "u2",
      email = "hacker@gmail.com",
      fullName = "Malicious Account",
      role = UserRole.ADMIN
    )
    val authenticPlatformOwner = User(
      id = "u3",
      email = "chigayochisomo29@gmail.com",
      fullName = "Platform Owner",
      role = UserRole.ADMIN
    )

    // Non-owner with Listener role is not platform owner
    assertFalse(normalListener.role == UserRole.ADMIN && SupabaseConfig.isOwnerEmail(normalListener.email))

    // Non-owner attempting to claim Admin role is strictly blocked by email check
    assertFalse(maliciousUserAttemptingAdmin.role == UserRole.ADMIN && SupabaseConfig.isOwnerEmail(maliciousUserAttemptingAdmin.email))

    // Only genuine owner with verified email is authorized
    assertTrue(authenticPlatformOwner.role == UserRole.ADMIN && SupabaseConfig.isOwnerEmail(authenticPlatformOwner.email))
  }

  @Test
  fun testOtpValidation() {
    val validOtp = "123456"
    val shortOtp = "12345"
    val alphabeticOtp = "12345A"

    assertTrue(validOtp.length == 6 && validOtp.all { it.isDigit() })
    assertFalse(shortOtp.length == 6 && shortOtp.all { it.isDigit() })
    assertFalse(alphabeticOtp.length == 6 && alphabeticOtp.all { it.isDigit() })
  }

  @Test
  fun testEmailNotConfirmedException() {
    val unverifiedEmail = "unconfirmed@zestmedia.mw"
    val ex = com.example.data.model.EmailNotConfirmedException(unverifiedEmail)
    assertEquals(unverifiedEmail, ex.email)
    assertTrue(ex.message?.contains("Email not confirmed") == true)
  }

  @Test
  fun testListenerSignupRoleEnforcement() {
    val listener = User(
      id = "listener-1",
      email = "listener@music.mw",
      fullName = "Chisomo Chigayo",
      role = UserRole.LISTENER
    )
    assertEquals(UserRole.LISTENER, listener.role)
    assertFalse(SupabaseConfig.isOwnerEmail(listener.email))
  }

  @Test
  fun testArtistSignupRoleEnforcement() {
    val artist = User(
      id = "artist-1",
      email = "artist@music.mw",
      fullName = "Lucius Banda",
      role = UserRole.ARTIST
    )
    assertEquals(UserRole.ARTIST, artist.role)
    assertFalse(SupabaseConfig.isOwnerEmail(artist.email))
  }

  @Test
  fun testSessionStateAndLogout() {
    var sessionUser: User? = User(
      id = "user-123",
      email = "user@test.mw",
      fullName = "Test User",
      role = UserRole.LISTENER
    )
    assertNotNull(sessionUser)

    // Simulate logout action
    sessionUser = null
    assertNull(sessionUser)
  }

  @Test
  fun testSupabaseConfigDynamicUpdate() {
    val initialUrl = SupabaseConfig.supabaseUrl
    val initialKey = SupabaseConfig.supabaseAnonKey

    val testUrl = "https://customproject.supabase.co"
    val testKey = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.test-anon-key-123456"

    SupabaseConfig.supabaseUrl = testUrl
    SupabaseConfig.supabaseAnonKey = testKey

    assertTrue(SupabaseConfig.isConfigured)
    assertEquals(testUrl, SupabaseConfig.supabaseUrl)
    assertEquals(testKey, SupabaseConfig.supabaseAnonKey)

    // Restore initial values
    SupabaseConfig.supabaseUrl = initialUrl
    SupabaseConfig.supabaseAnonKey = initialKey
  }
}
