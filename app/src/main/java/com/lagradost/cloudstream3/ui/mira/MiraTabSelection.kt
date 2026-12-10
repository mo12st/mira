package com.lagradost.cloudstream3.ui.mira

/**
 * Which tab the bar draws as selected.
 *
 * The bar used to follow the destination only when the destination was itself a tab. A page that
 * lives inside a tab (Settings, a plugin page, a repository page) is not a tab, so arriving there
 * left the previous tab underlined: pressing You could restore a saved stack and land on Settings
 * with Library still marked as the current place. The bar is telling a person where they are, so it
 * has to agree with the screen.
 *
 * It now follows the tab that was pressed, and moves only when a tab destination is actually
 * reached. That holds for every tab and for the pages that live inside one.
 */
class MiraTabSelection(
    private val tabIds: List<Int>,
    initialTabId: Int,
) {
    var selectedTabId: Int = initialTabId
        private set

    /** A tab was pressed, whatever page the tab restores. */
    fun onTabPressed(tabId: Int) {
        if (tabId in tabIds) selectedTabId = tabId
    }

    /** A destination arrived; only a tab destination moves the bar. */
    fun onDestinationChanged(destinationId: Int) {
        if (destinationId in tabIds) selectedTabId = destinationId
    }
}
