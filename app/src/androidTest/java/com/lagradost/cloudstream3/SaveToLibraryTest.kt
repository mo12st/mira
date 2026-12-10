package com.lagradost.cloudstream3

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lagradost.cloudstream3.ui.WatchType
import com.lagradost.cloudstream3.ui.result.ResultViewModel2
import com.lagradost.cloudstream3.utils.DataStoreHelper
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Seeds one title into the app's own store, runs the exact call the details page's
 * قائمتي control runs, and checks the title landed in the library store.
 *
 * This is the deterministic replacement for the emulator walk, which could not get
 * past the save step.
 */
@RunWith(AndroidJUnit4::class)
class SaveToLibraryTest {

    @Suppress("DEPRECATION_ERROR")
    private fun seedTitle(): MovieLoadResponse {
        return MovieLoadResponse(
            name = "MIRA Library Save Check",
            url = "https://mira.invalid/save-check",
            apiName = "MiraSaveTest",
            type = TvType.Movie,
            dataUrl = "https://mira.invalid/save-check/watch",
        )
    }

    @Test
    fun saving_a_seeded_title_puts_it_in_the_library() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val page = seedTitle()

        val before = DataStoreHelper.getAllBookmarkedData().any { it.url == page.url }
        assertFalse("precondition: the seeded title must not be in the library yet", before)

        // Exactly what ResultFragmentPhone's secondary action does when قائمتي is tapped.
        val viewModel = ResultViewModel2()
        viewModel.updateWatchStatus(WatchType.PLANTOWATCH, context, loadResponse = page)

        val saved = DataStoreHelper.getAllBookmarkedData().filter { it.url == page.url }
        assertTrue(
            "tapping قائمتي left the library store empty for ${page.url}",
            saved.isNotEmpty()
        )
        assertTrue(
            "the library entry does not name the title",
            saved.any { it.name == page.name }
        )
    }
}
