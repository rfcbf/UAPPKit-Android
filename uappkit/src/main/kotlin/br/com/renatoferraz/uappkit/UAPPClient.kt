package br.com.renatoferraz.uappkit

import android.util.Base64
import java.net.URLEncoder
import java.util.UUID
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal data class UAPPConfiguration(val projectId: String, val host: String) {
    fun function(name: String) = "$host/functions/v1/$name"

    companion object {
        const val DEFAULT_HOST = "https://qyjxwtvfmrkfcvisipke.supabase.co"
    }
}

/** A pessoa conectada no app. O UAPP recebe só o nome, junto do que ela escreve. */
internal data class UAPPIdentity(val userId: String, val displayName: String?, val traits: Map<String, String>)

/** Os pedidos ao UAPP. A participação é anônima: vai o número da instalação, e nunca a conta do app. */
internal class UAPPClient(
    private val configuration: UAPPConfiguration,
    private val transport: UAPPTransport,
    private val installationId: String,
    private val language: () -> String,
    private val identity: () -> UAPPIdentity? = { null },
) {
    @Volatile
    var project: UAPPProject? = null
        private set

    suspend fun feedback(itemId: String? = null): UAPPFeedbackResponse {
        val page = get("feedback", UAPPFeedbackResponse.serializer(), listOfNotNull(itemId?.let { "itemId" to it }))
        return page.copy(statuses = page.statuses.sortedBy { it.position })
    }

    suspend fun roadmap(): List<UAPPRoadmapColumn> {
        val response = get("roadmap", UAPPFeedbackResponse.serializer())
        return response.statuses.filter { it.isRoadmapVisible ?: true }.sortedBy { it.position }
            .map { status -> UAPPRoadmapColumn(status, response.items.filter { it.statusId == status.id }) }
    }

    /** `system` diz ao servidor quais novidades mandar; o servidor antigo ignora, e o filtro daqui resolve. */
    suspend fun changelog(cursor: String? = null, limit: Int = 10): UAPPChangelogResponse {
        val query = listOfNotNull("system" to "android", cursor?.let { "cursor" to it })
        val page = get("changelog", UAPPChangelogResponse.serializer(), query, limit)
        return page.copy(entries = page.entries.filter { it.isForAndroid })
    }

    suspend fun about(): UAPPAbout = get("about", UAPPAboutResponse.serializer(), limit = 1).about

    /** Todas as páginas de comentários. Um servidor que repete o cursor não prende o aparelho num laço. */
    suspend fun comments(itemId: String): List<UAPPComment> {
        val result = mutableListOf<UAPPComment>()
        val seen = mutableSetOf<String>()
        var cursor: String? = null
        do {
            val query = listOfNotNull("itemId" to itemId, cursor?.let { "cursor" to it })
            val page = get("comments", UAPPCommentsResponse.serializer(), query)
            result += page.comments
            cursor = page.nextCursor
            if (cursor != null && !seen.add(cursor)) throw UAPPKitException.InvalidResponse()
        } while (cursor != null)
        return result.distinctBy { it.id }
    }

    suspend fun submitFeedback(
        title: String, body: String, category: UAPPFeedbackCategory, images: List<ByteArray> = emptyList(),
    ) {
        post("public-feedback-submit") {
            put("title", title)
            put("body", body)
            put("category", category.key)
            identity()?.displayName?.let { put("displayName", it) }
            putImages(images)
        }
    }

    suspend fun submitComment(itemId: String, body: String, parentId: String?, images: List<ByteArray> = emptyList()) {
        post("public-feedback-interact") {
            put("itemId", itemId)
            put("action", "comment")
            put("body", body)
            parentId?.let { put("parentCommentId", it) }
            identity()?.displayName?.let { put("displayName", it) }
            putImages(images)
        }
    }

    suspend fun vote(itemId: String, enabled: Boolean, commentId: String? = null) {
        post("public-feedback-interact") {
            put("itemId", itemId)
            put("action", "vote")
            put("enabled", enabled)
            commentId?.let { put("commentId", it) }
        }
    }

    private suspend fun <T : UAPPProjectResponse> get(
        resource: String,
        serializer: DeserializationStrategy<T>,
        query: List<Pair<String, String>> = emptyList(),
        limit: Int = 50,
    ): T {
        val all = listOf("slug" to configuration.projectId, "resource" to resource, "limit" to "$limit") + query
        val url = configuration.function("public-feedback") + all.joinToString("&", "?") { (name, value) ->
            "$name=${URLEncoder.encode(value, "UTF-8")}"
        }
        val response = transport.send(UAPPRequest("GET", url, headers() + ("x-uapp-installation-id" to installationId)))
        if (response.status !in 200..299) throw failure(response)
        return try {
            UAPPJson.decodeFromString(serializer, response.body).also { project = it.project ?: project }
        } catch (_: IllegalArgumentException) {
            throw UAPPKitException.InvalidResponse()
        } catch (_: java.time.DateTimeException) {
            throw UAPPKitException.InvalidResponse()
        }
    }

    private suspend fun post(function: String, payload: JsonObjectBuilder.() -> Unit): UAPPSubmitResponse {
        val body: JsonObject = buildJsonObject {
            put("slug", configuration.projectId)
            put("installationId", installationId)
            payload()
        }
        val headers = headers() + mapOf(
            "Content-Type" to "application/json",
            "idempotency-key" to UUID.randomUUID().toString(),
        )
        val response = transport.send(UAPPRequest("POST", configuration.function(function), headers, body.toString()))
        if (response.status !in 200..299) throw failure(response)
        return try {
            UAPPJson.decodeFromString(UAPPSubmitResponse.serializer(), response.body)
        } catch (_: SerializationException) {
            throw UAPPKitException.InvalidResponse()
        }
    }

    private fun headers() = mapOf("x-uapp-project" to configuration.projectId, "Accept-Language" to language())

    private fun failure(response: UAPPResponse): UAPPKitException {
        val error = runCatching { UAPPJson.decodeFromString(UAPPErrorResponse.serializer(), response.body) }.getOrNull()
        project = error?.project ?: project
        return UAPPKitException.Http(response.status, error?.error)
    }

    private fun JsonObjectBuilder.putImages(images: List<ByteArray>) {
        if (images.isEmpty()) return
        put(
            "images",
            buildJsonArray {
                images.take(UAPPImages.LIMIT).forEach { image ->
                    addJsonObject {
                        put("mimeType", "image/jpeg")
                        put("base64", Base64.encodeToString(image, Base64.NO_WRAP))
                    }
                }
            },
        )
    }
}
