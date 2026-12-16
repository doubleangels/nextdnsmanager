package com.doubleangels.nextdnsmanagement

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.shell.LockScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The lock screen alone, because the managed device has no screen lock to authenticate with. */
@RunWith(AndroidJUnit4::class)
class GateScreensTest {

    @get:Rule
    val rule = createComposeRule()

    private fun str(id: Int): String = ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

    @Test
    fun lockScreenAsksThePlatformToUnlock() {
        var unlocks = 0
        var wipes = 0
        rule.setContent { AppTheme { LockScreen(canUnlock = true, onUnlock = { unlocks++ }, onWipe = { wipes++ }) } }
        rule.onNodeWithText(str(R.string.unlock_title)).performClick()
        assertEquals(1, unlocks)
        assertEquals(0, rule.onAllNodesWithText(str(R.string.sign_out_wipe)).fetchSemanticsNodes().size)
    }

    @Test
    fun withoutAScreenLockTheOnlyWayOutIsAConfirmedWipe() {
        var wipes = 0
        rule.setContent { AppTheme { LockScreen(canUnlock = false, onUnlock = {}, onWipe = { wipes++ }) } }
        assertEquals(0, rule.onAllNodesWithText(str(R.string.unlock_title)).fetchSemanticsNodes().size)
        rule.onNode(hasText(str(R.string.sign_out_wipe)) and hasClickAction()).performClick()
        assertEquals(0, wipes)
        rule.onAllNodes(hasText(str(R.string.sign_out_wipe)) and hasClickAction()).let { nodes ->
            nodes[nodes.fetchSemanticsNodes().size - 1].performClick()
        }
        assertEquals(1, wipes)
    }
}
