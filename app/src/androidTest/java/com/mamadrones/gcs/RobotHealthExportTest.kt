package com.mamadrones.gcs

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.core.health.HealthKind
import com.mamadrones.gcs.core.health.HealthStatus
import com.mamadrones.gcs.core.health.RobotHealthSnapshot
import com.mamadrones.gcs.core.health.StoredHealthEvent
import com.mamadrones.gcs.domain.model.VehicleState
import com.mamadrones.gcs.presentation.dashboard.HealthHistoryUiState
import com.mamadrones.gcs.presentation.screens.RobotHealthScreen
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import java.io.File
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The document callback is synthetic; only a uniquely named test-cache file can be written. */
class RobotHealthExportTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()

    private class CacheDocumentRegistry(private val context: Context, private val file: File) : ActivityResultRegistry() {
        var launches = 0
        var cancelPicker = true
        var requestedType: String? = null
        var requestedTitle: String? = null

        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>,
            input: I, options: ActivityOptionsCompat?) {
            launches++
            val intent = contract.createIntent(context, input)
            requestedType = intent.type
            requestedTitle = intent.getStringExtra(Intent.EXTRA_TITLE)
            if (cancelPicker) dispatchResult(requestCode, Activity.RESULT_CANCELED, Intent())
            else dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
        }
    }

    @Test fun exportNeedsConsentAndWritesOnlyFixedFieldsToSelectedTestFile() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "health-export-test-${UUID.randomUUID()}.csv")
        val registry = CacheDocumentRegistry(context, file)
        val owner = object : ActivityResultRegistryOwner { override val activityResultRegistry = registry }
        val row = StoredHealthEvent(HealthKind.GPS, HealthStatus.RTK_FLOAT,
            1_700_000_000_000L, 1_700_000_001_000L, 3)
        try {
            compose.setContent {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                    MamaGcsTheme {
                        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                            RobotHealthScreen(RobotHealthSnapshot(), VehicleState(), Modifier.safeDrawingPadding(),
                                HealthHistoryUiState(listOf(row), loading = false))
                        }
                    }
                }
            }
            compose.onNodeWithText("History").performClick()
            assertFalse(file.exists())
            compose.onNodeWithText("Export CSV").performClick()
            compose.onNodeWithText("The CSV contains timestamps and fixed health states. The selected document provider may sync or share it outside this app's encryption.").assertIsDisplayed()
            assertEquals(0, registry.launches)
            assertFalse(file.exists())
            compose.onNodeWithText("Cancel").performClick()
            assertEquals(0, registry.launches)
            assertFalse(file.exists())

            compose.onNodeWithText("Export CSV").performClick()
            compose.onNodeWithText("Choose destination").performClick()
            assertEquals(1, registry.launches)
            assertFalse(file.exists())

            registry.cancelPicker = false
            compose.onNodeWithText("Export CSV").performClick()
            compose.onNodeWithText("Choose destination").performClick()
            assertEquals(2, registry.launches)
            assertEquals("text/csv", registry.requestedType)
            assertEquals("mama-rover-health-history.csv", registry.requestedTitle)
            compose.waitUntil(5_000) { file.exists() && file.length() > 0 }
            compose.onNodeWithText("History exported. Protect the selected file.").assertIsDisplayed()
            assertEquals("first_utc,last_utc,category,state,count\r\n" +
                "2023-11-14T22:13:20Z,2023-11-14T22:13:21Z,GPS / RTK,RTK float,3\r\n",
                file.readText(Charsets.UTF_8))
        } finally {
            if (file.exists()) assertTrue("unique export test file cleanup", file.delete())
        }
    }
}
