package by.myscooldiary.app

import by.myscooldiary.app.ui.components.BannerKind
import by.myscooldiary.app.ui.components.ConnectivityBannerSpec
import by.myscooldiary.app.ui.components.ConnectivityBannerTransitions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectivityBannerTest {
    private val transitions = ConnectivityBannerTransitions()

    @Test
    fun offlineAtStart_showsBannerAndCollapsesToLine() {
        val start = transitions.initial(online = false)
        assertEquals(BannerKind.OFFLINE, start.kind)
        assertTrue(start.expanded)
        assertEquals(3_000L, transitions.duration(start.kind))

        val collapsed = transitions.afterTimeout(start.kind)
        assertEquals(BannerKind.OFFLINE, collapsed.kind)
        assertFalse(collapsed.expanded)
    }

    @Test
    fun onlineAtStart_showsNothing() {
        assertEquals(BannerKind.NONE, transitions.initial(online = true).kind)
    }

    @Test
    fun restored_showsGreenBannerThenDisappears() {
        val restored = transitions.changed(online = true)
        assertEquals(BannerKind.RESTORED, restored.kind)
        assertEquals(ConnectivityBannerSpec.RESTORED_MS, transitions.duration(restored.kind))
        assertEquals(BannerKind.NONE, transitions.afterTimeout(restored.kind).kind)
    }

    @Test
    fun connectionLostAgain_showsBlueBanner() {
        assertEquals(BannerKind.OFFLINE, transitions.changed(online = false).kind)
        assertEquals(ConnectivityBannerSpec.OFFLINE_MS, ConnectivityBannerSpec.OFFLINE_MS)
    }
}
