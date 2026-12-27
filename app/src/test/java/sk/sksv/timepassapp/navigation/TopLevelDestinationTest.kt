package sk.sksv.timepassapp.navigation

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Test
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral

class TopLevelDestinationTest {

    @Test
    fun topLevelDestinations_containFiveExpectedTabsInOrder() {
        val routes = TopLevelDestination.entries.map { it.route }

        assertEquals(listOf("home", "search", "reels", "create", "profile"), routes)
    }

    @Test
    fun topLevelDestinations_haveUniqueRoutes() {
        val routes = TopLevelDestination.entries.map { it.route }

        assertEquals(routes.size, routes.toSet().size)
    }

    @Test
    fun timeHopCoral_matchesAgreedBurntCoralHex() {
        assertEquals(0xFFC4553A.toInt(), TimeHopCoral.toArgb())
    }
}
