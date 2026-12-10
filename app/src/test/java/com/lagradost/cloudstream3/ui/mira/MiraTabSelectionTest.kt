package com.lagradost.cloudstream3.ui.mira

import org.junit.Assert.assertEquals
import org.junit.Test

class MiraTabSelectionTest {
    private val home = 1
    private val search = 2
    private val library = 3
    private val you = 4
    private val settings = 9
    private val extensions = 10
    private val downloads = 11

    private fun selection(startOn: Int = home) =
        MiraTabSelection(listOf(home, search, library, you), startOn)

    @Test
    fun pressingYouAndLandingOnSettingsKeepsYouSelected() {
        val bar = selection(library)
        bar.onTabPressed(you)
        // The You tab restores the page it was last left on, which is not a tab.
        bar.onDestinationChanged(settings)
        assertEquals(you, bar.selectedTabId)
    }

    @Test
    fun everyTabSelectsItselfWhenPressed() {
        for (tab in listOf(home, search, library, you)) {
            val bar = selection()
            bar.onTabPressed(tab)
            assertEquals(tab, bar.selectedTabId)
        }
    }

    @Test
    fun aPageInsideATabLeavesThatTabSelected() {
        val bar = selection()
        bar.onTabPressed(library)
        bar.onDestinationChanged(downloads)
        assertEquals(library, bar.selectedTabId)
    }

    @Test
    fun aTabDestinationSelectsThatTab() {
        val bar = selection()
        bar.onTabPressed(you)
        bar.onDestinationChanged(you)
        assertEquals(you, bar.selectedTabId)
        bar.onDestinationChanged(search)
        assertEquals(search, bar.selectedTabId)
    }

    @Test
    fun aPageInsideYouDoesNotFallBackToTheLastTab() {
        val bar = selection(search)
        bar.onTabPressed(you)
        bar.onDestinationChanged(extensions)
        bar.onDestinationChanged(settings)
        assertEquals(you, bar.selectedTabId)
    }

    @Test
    fun somethingThatIsNotATabChangesNothing() {
        val bar = selection()
        bar.onTabPressed(search)
        bar.onTabPressed(settings)
        assertEquals(search, bar.selectedTabId)
    }
}
