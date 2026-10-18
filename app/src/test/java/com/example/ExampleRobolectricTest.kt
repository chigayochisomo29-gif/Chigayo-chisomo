package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Zest Media", appName)
  }

  @Test
  fun `verify database initialization and repository creation`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = com.example.data.local.ZestDatabase.getInstance(context)
    val repo = com.example.data.repository.ZestMediaRepository(context, db)
    org.junit.Assert.assertNotNull(repo)
    org.junit.Assert.assertNotNull(repo.sessionManager)
    org.junit.Assert.assertNotNull(repo.supabaseClient)
  }
}
