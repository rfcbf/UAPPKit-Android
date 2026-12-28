package br.com.renatoferraz.uappkit

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class UAPPRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String>,
    val body: String? = null,
)

internal data class UAPPResponse(val status: Int, val body: String)

/** Quem leva o pedido ao servidor. Nos testes, um de mentira. */
internal fun interface UAPPTransport {
    suspend fun send(request: UAPPRequest): UAPPResponse
}

sealed class UAPPKitException(message: String) : Exception(message) {
    class NotConfigured : UAPPKitException("UAPPKit não configurado. Chame UAPPKit.setup(context, projectId) primeiro.")
    class Http(val status: Int, val serverMessage: String?) :
        UAPPKitException("UAPP respondeu $status${serverMessage?.let { ": $it" } ?: ""}.")
    class InvalidResponse : UAPPKitException("Resposta do UAPP em formato inesperado.")
    class Transport(detail: String?) : UAPPKitException("Falha de comunicação com o UAPP: $detail.")
}

internal class UAPPHttpTransport(private val timeoutMillis: Int = 15_000) : UAPPTransport {
    override suspend fun send(request: UAPPRequest): UAPPResponse = withContext(Dispatchers.IO) {
        try {
            val connection = URL(request.url).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = request.method
                connection.connectTimeout = timeoutMillis
                connection.readTimeout = timeoutMillis
                connection.useCaches = false
                request.headers.forEach(connection::setRequestProperty)
                request.body?.let { body ->
                    connection.doOutput = true
                    connection.outputStream.use { it.write(body.toByteArray()) }
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                UAPPResponse(status, stream?.use { it.readBytes().decodeToString() }.orEmpty())
            } finally {
                connection.disconnect()
            }
        } catch (error: IOException) {
            throw UAPPKitException.Transport(error.message)
        }
    }
}
