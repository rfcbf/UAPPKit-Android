package br.com.renatoferraz.uappkit

import android.content.SharedPreferences
import androidx.core.content.edit
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** O caminho até a assinatura: abrir o app, ver os planos e comprar. Nada aqui identifica a pessoa. */
sealed class UAPPFunnelEvent(internal val name: String) {
    data object AppOpened : UAPPFunnelEvent("app_opened")
    data class PaywallViewed(val from: String? = null) : UAPPFunnelEvent("paywall_viewed")
    data class PurchaseStarted(val product: String) : UAPPFunnelEvent("purchase_started")
    data class PurchaseCompleted(val product: String) : UAPPFunnelEvent("purchase_completed")
    data class PurchaseCancelled(val product: String) : UAPPFunnelEvent("purchase_cancelled")
    data class PurchaseFailed(val product: String) : UAPPFunnelEvent("purchase_failed")
    data class PurchasePending(val product: String) : UAPPFunnelEvent("purchase_pending")
    data class PurchaseRestored(val product: String?) : UAPPFunnelEvent("purchase_restored")

    internal val source: String?
        get() = (this as? PaywallViewed)?.from?.trim()?.lowercase()
            ?.map { if (it in 'a'..'z' || it in '0'..'9' || it in "_.-") it else '_' }
            ?.joinToString("")?.take(64)?.ifEmpty { null }

    internal val productId: String?
        get() = when (this) {
            is AppOpened, is PaywallViewed -> null
            is PurchaseStarted -> product
            is PurchaseCompleted -> product
            is PurchaseCancelled -> product
            is PurchaseFailed -> product
            is PurchasePending -> product
            is PurchaseRestored -> product
        }?.trim()?.take(200)?.ifEmpty { null }
}

@Serializable
internal data class UAPPQueuedEvent(
    val id: String,
    val name: String,
    val source: String? = null,
    val productId: String? = null,
    val appVersion: String? = null,
    val occurredAt: String,
)

@Serializable
private data class UAPPFunnelRequest(val slug: String, val installationId: String, val events: List<UAPPQueuedEvent>)

/** Guarda os eventos no aparelho e manda quando dá: sem internet, eles esperam a próxima vez. */
internal class UAPPFunnelTracker(
    private val configuration: UAPPConfiguration,
    private val transport: UAPPTransport,
    private val storage: SharedPreferences,
    private val installationId: String,
    private val appVersion: String?,
    private val now: () -> Instant = Instant::now,
) {
    private val queueLock = Mutex()
    private val sendLock = Mutex()
    private val queueKey = "funnel.queue.${configuration.projectId}"
    private val lastOpenedKey = "funnel.lastAppOpened.${configuration.projectId}"
    private val events = ListSerializer(UAPPQueuedEvent.serializer())

    fun pending(): List<UAPPQueuedEvent> = storage.getString(queueKey, null)
        ?.let { runCatching { UAPPJson.decodeFromString(events, it) }.getOrNull() }.orEmpty()

    private fun store(queue: List<UAPPQueuedEvent>) = storage.edit {
        if (queue.isEmpty()) remove(queueKey) else putString(queueKey, UAPPJson.encodeToString(events, queue.takeLast(MAX_QUEUED)))
    }

    /** `false` quando é a mesma visita: abrir de novo em menos de 30 minutos não conta outra vez. */
    suspend fun record(event: UAPPFunnelEvent): Boolean = queueLock.withLock {
        val date = now()
        if (event == UAPPFunnelEvent.AppOpened) {
            val last = storage.getLong(lastOpenedKey, 0).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
            if (last != null && !date.isBefore(last) && Duration.between(last, date) < OPENED_INTERVAL) return false
            storage.edit { putLong(lastOpenedKey, date.toEpochMilli()) }
        }
        store(
            pending() + UAPPQueuedEvent(
                UUID.randomUUID().toString(), event.name, event.source, event.productId, appVersion?.take(32),
                date.truncatedTo(ChronoUnit.MILLIS).toString(),
            ),
        )
        true
    }

    suspend fun flush() {
        if (!sendLock.tryLock()) return
        try {
            while (true) {
                val batch = pending().take(BATCH)
                if (batch.isEmpty()) return
                val status = send(batch) ?: return
                // Lote recusado de vez também sai da fila, para não travar os próximos.
                val isPermanent = status in 200..299 || (status in 400..499 && status != 408 && status != 429)
                if (!isPermanent) return
                val sent = batch.map { it.id }.toSet()
                queueLock.withLock { store(pending().filterNot { it.id in sent }) }
            }
        } finally {
            sendLock.unlock()
        }
    }

    private suspend fun send(batch: List<UAPPQueuedEvent>): Int? {
        val body = UAPPFunnelRequest(configuration.projectId, installationId, batch)
        val headers = mapOf("Content-Type" to "application/json", "x-uapp-project" to configuration.projectId)
        val json = UAPPJson.encodeToString(UAPPFunnelRequest.serializer(), body)
        return try {
            transport.send(UAPPRequest("POST", configuration.function("public-app-events"), headers, json)).status
        } catch (_: UAPPKitException) {
            null
        }
    }

    companion object {
        const val MAX_QUEUED = 200
        const val BATCH = 50
        val OPENED_INTERVAL: Duration = Duration.ofMinutes(30)
    }
}
