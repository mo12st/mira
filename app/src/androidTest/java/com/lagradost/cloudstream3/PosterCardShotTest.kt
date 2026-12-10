package com.lagradost.cloudstream3

import android.graphics.Bitmap
import androidx.compose.ui.platform.ComposeView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lagradost.cloudstream3.ui.mira.MiraDetailsAction
import com.lagradost.cloudstream3.ui.mira.MiraDetailsHandlers
import com.lagradost.cloudstream3.ui.mira.MiraDetailsScreen
import com.lagradost.cloudstream3.ui.mira.MiraDetailsState
import com.mira.app.R
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Renders the details page with a title that has no poster URL and photographs it.
 *
 * This is a constructed state, not a walk frame: the walk can only show it when a provider
 * happens to return a title without a poster, and the point of the state is what the card looks
 * like when there is nothing to draw.
 */
@RunWith(AndroidJUnit4::class)
class PosterCardShotTest {

    @Test
    fun details_page_without_a_poster_url() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val noPoster = context.getString(R.string.mira_no_poster)

        val state = MiraDetailsState(
            title = "Avatar: Fire and Ash",
            poster = null,
            backdrop = null,
            kind = "Movie",
            meta = "PGMED · 2025",
            plot = "Jake Sully and Neytiri encounter the Ash People, a hostile clan of Na'vi.",
            primaryLabel = "شغّل",
            secondary = listOf(
                MiraDetailsAction(
                    label = "قائمتي",
                    icon = R.drawable.ic_baseline_bookmark_24,
                    onClick = {},
                )
            ),
            noPosterLabel = noPoster,
        )

        // A fresh install asks for notification permission on first launch, and that dialog sat
        // over the page in the first frame. Granted before the activity starts, so it never shows.
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("pm grant " + context.packageName + " android.permission.POST_NOTIFICATIONS")
            .close()

        val scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { activity ->
            val host = ComposeView(activity).apply {
                setContent {
                    MiraDetailsScreen(state = state, handlers = MiraDetailsHandlers())
                }
            }
            activity.setContentView(host)
        }
        Thread.sleep(2500)

        val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation()
            .uiAutomation
            .takeScreenshot()
        // The app's own files dir: it is always writable, and a debug build lets the CI pull it
        // with run-as, which a scoped external dir does not reliably allow.
        val out = File(context.filesDir, "details-no-poster.png")
        FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        android.util.Log.i("PosterCardShotTest", "wrote " + out.absolutePath + " " + out.length())
        assertTrue("the frame was not written to " + out.absolutePath, out.length() > 0)
    }
}
