package br.com.renatoferraz.uappkit

import android.content.Context
import java.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UAPPFunnelTest {
    private val server = FakeServer()
    private var now = Instant.parse("2026-12-28T12:00:00.123456Z")
    private val storage by lazy { app.getSharedPreferences("funil", Context.MODE_PRIVATE) }

    private fun tracker() =
        UAPPFunnelTracker(UAPPConfiguration("teste", "https://uapp.invalid"), server, storage, "instalacao", "1.0") { now }

    @Test
    fun `abrir de novo em menos de meia hora nao conta`() = runTest {
        val tracker = tracker()
        assertTrue(tracker.record(UAPPFunnelEvent.AppOpened))
        now = now.plusSeconds(29 * 60)
        assertFalse(tracker.record(UAPPFunnelEvent.AppOpened))
        now = now.plusSeconds(61)
        assertTrue(tracker.record(UAPPFunnelEvent.AppOpened))
        now = now.minusSeconds(86_400)
        assertTrue("relógio atrasado não trava", tracker.record(UAPPFunnelEvent.AppOpened))
        assertEquals("2026-12-28T12:00:00.123Z", tracker.pending().first().occurredAt)
    }

    @Test
    fun `sem internet os eventos esperam e saem em lotes`() = runTest {
        server.isOffline = true
        repeat(210) { tracker().record(UAPPFunnelEvent.PaywallViewed("tela $it")) }
        tracker().flush()
        assertEquals(200, tracker().pending().size)
        assertEquals("tela_10", tracker().pending().first().source)
        server.isOffline = false
        server.requests.clear()
        tracker().flush()
        assertEquals(4, server.requests.size)
        assertEquals(50, server.body(server.requests.first()).getValue("events").jsonArray.size)
        assertTrue(tracker().pending().isEmpty())
    }

    @Test
    fun `recusa definitiva sai da fila e a passageira fica`() = runTest {
        val tracker = tracker()
        tracker.record(UAPPFunnelEvent.PurchaseStarted("mensal"))
        for (status in listOf(500, 408, 429)) {
            server.answers["public-app-events"] = UAPPResponse(status, "")
            tracker.flush()
            assertEquals(1, tracker.pending().size)
        }
        server.answers["public-app-events"] = UAPPResponse(400, "")
        tracker.flush()
        assertTrue(tracker.pending().isEmpty())
    }

    @Test
    fun `cada evento leva so o que e dele`() {
        assertEquals("ajustes_pro", UAPPFunnelEvent.PaywallViewed(" Ajustes Pro ").source)
        assertNull(UAPPFunnelEvent.PaywallViewed("  ").source)
        assertNull(UAPPFunnelEvent.AppOpened.source)
        assertNull(UAPPFunnelEvent.PaywallViewed("x").productId)
        val events = mapOf(
            UAPPFunnelEvent.PurchaseStarted("p") to "purchase_started",
            UAPPFunnelEvent.PurchaseCompleted("p") to "purchase_completed",
            UAPPFunnelEvent.PurchaseCancelled("p") to "purchase_cancelled",
            UAPPFunnelEvent.PurchaseFailed("p") to "purchase_failed",
            UAPPFunnelEvent.PurchasePending("p") to "purchase_pending",
            UAPPFunnelEvent.PurchaseRestored("p") to "purchase_restored",
        )
        events.forEach { (event, name) ->
            assertEquals(name, event.name)
            assertEquals("p", event.productId)
        }
        assertNull(UAPPFunnelEvent.PurchaseRestored(null).productId)
    }
}
