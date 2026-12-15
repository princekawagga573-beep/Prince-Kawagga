package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.EnvironmentMode
import com.example.domain.model.ExnessAccountType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string resources from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("ANDRAX", context.getString(R.string.app_name))
    assertEquals("DEMO", context.getString(R.string.env_demo_label))
    assertEquals("REAL • READ-ONLY", context.getString(R.string.env_real_readonly_label))
    assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    assertTrue(context.getString(R.string.real_readonly_banner).contains("Read-Only"))
  }

  @Test
  fun `environment isolation enforces real read-only mode`() {
    assertEquals(EnvironmentMode.DEMO, EnvironmentMode.fromRaw("DEMO"))
    assertEquals(EnvironmentMode.REAL_READ_ONLY, EnvironmentMode.fromRaw("REAL_READ_ONLY"))
    assertEquals(EnvironmentMode.DEMO, EnvironmentMode.fromRaw("UNKNOWN"))
    assertFalse(EnvironmentMode.REAL_READ_ONLY == EnvironmentMode.DEMO)
    assertEquals("Exness Raw Spread", ExnessAccountType.RAW_SPREAD.label)
  }
}
