package br.com.renatoferraz.uappkit

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UAPPClientTest {
    private val server = FakeServer()
    private val client by lazy { FakeServer.client(server, UAPPIdentity("u1", "Ana", emptyMap())) }

    private suspend fun failure(action: suspend () -> Unit): UAPPKitException =
        try {
            action()
            throw AssertionError("devia falhar")
        } catch (error: UAPPKitException) {
            error
        }

    @Test
    fun `sugestoes chegam com os status em ordem e o desconhecido nao derruba`() = runTest {
        val page = client.feedback()
        assertEquals(listOf("s1", "s2", "s3"), page.statuses.map { it.id })
        assertEquals(listOf("a", "b", "c"), page.items.map { it.id })
        assertNull(page.items[2].category)
        assertEquals("#D9534F", client.project?.primaryColor)
        val request = server.requests.single()
        assertEquals("https://uapp.invalid/functions/v1/public-feedback?slug=teste&resource=feedback&limit=50", request.url)
        assertEquals("teste", request.headers["x-uapp-project"])
        assertEquals("instalacao", request.headers["x-uapp-installation-id"])
        assertEquals("pt-BR", request.headers["Accept-Language"])
    }

    @Test
    fun `roadmap agrupa por status e esconde a coluna que o dono escondeu`() = runTest {
        server.answers["roadmap"] = UAPPResponse(
            200,
            """{"items":[${FakeServer.items}],"statuses":[{"id":"s2","key":"done","name":"x","position":2,"is_roadmap_visible":false},
                {"id":"s1","key":"planned","name":"y","position":1}]}""",
        )
        val column = client.roadmap().single()
        assertEquals("s1", column.status.id)
        assertEquals(listOf("a"), column.items.map { it.id })
    }

    @Test
    fun `novidade so do iPhone nao aparece`() = runTest {
        assertEquals(listOf("v19", "v110"), client.changelog().entries.map { it.slug })
        assertTrue("system=android" in server.requests.single().url)
    }

    @Test
    fun `comentarios juntam as paginas e um cursor repetido nao prende`() = runTest {
        assertEquals(3, client.comments("a").size)
        server.answers["comments"] = UAPPResponse(200, """{"comments":[],"nextCursor":"igual"}""")
        assertTrue(failure { client.comments("a") } is UAPPKitException.InvalidResponse)
    }

    @Test
    fun `envios levam o nome da pessoa e nunca o numero da conta`() = runTest {
        client.submitFeedback("Título", "Corpo", UAPPFeedbackCategory.BUG, listOf(byteArrayOf(1), byteArrayOf(2), byteArrayOf(3)))
        client.submitComment("a", "Oi", "p")
        client.vote("a", false)
        client.vote("a", true, "p")
        val (feedback, comment, vote, commentVote) = server.posts.map(server::body)
        assertEquals("bug", feedback["category"]?.jsonPrimitive?.content)
        assertEquals("Ana", feedback["displayName"]?.jsonPrimitive?.content)
        val images = feedback.getValue("images").jsonArray
        assertEquals(2, images.size)
        assertEquals("AQ==", images[0].jsonObject["base64"]?.jsonPrimitive?.content)
        assertEquals("p", comment["parentCommentId"]?.jsonPrimitive?.content)
        assertFalse("images" in comment)
        assertEquals("false", vote["enabled"]?.jsonPrimitive?.content)
        assertFalse("commentId" in vote)
        assertEquals("p", commentVote["commentId"]?.jsonPrimitive?.content)
        assertTrue(server.posts.none { "u1" in it.body.orEmpty() })
        assertNotEquals(server.posts[0].headers["idempotency-key"], server.posts[1].headers["idempotency-key"])
    }

    @Test
    fun `erros do servidor dizem o que houve e o projeto ainda vem junto`() = runTest {
        server.answers["about"] = UAPPResponse(403, """{"error":"Conteúdo não público","project":{"slug":"teste","displayName":"X"}}""")
        val hidden = failure { client.about() } as UAPPKitException.Http
        assertEquals(403, hidden.status)
        assertEquals("Conteúdo não público", hidden.serverMessage)
        assertEquals("X", client.project?.displayName)
        server.answers["about"] = UAPPResponse(200, "<html>")
        assertTrue(failure { client.about() } is UAPPKitException.InvalidResponse)
        server.answers["comments"] = UAPPResponse(200, """{"comments":[{"id":"1","body":"x","createdAt":"ontem"}]}""")
        assertTrue(failure { client.comments("a") } is UAPPKitException.InvalidResponse)
        server.answers["public-feedback-submit"] = UAPPResponse(200, "[]")
        assertTrue(failure { client.submitFeedback("abc", "", UAPPFeedbackCategory.BUG) } is UAPPKitException.InvalidResponse)
        server.answers["public-feedback-interact"] = UAPPResponse(500, "")
        assertEquals("UAPP respondeu 500.", failure { client.vote("a", true) }.message)
    }

    @Test
    fun `transporte de verdade manda, le o erro e avisa quando nao ha servidor`() = runTest {
        val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        http.createContext("/") { exchange ->
            val answer = (exchange.requestMethod + exchange.requestHeaders.getFirst("X-Teste") + exchange.requestBody.readBytes().decodeToString()).toByteArray()
            exchange.sendResponseHeaders(if (exchange.requestURI.path == "/erro") 429 else 200, answer.size.toLong())
            exchange.responseBody.use { it.write(answer) }
        }
        http.start()
        val address = "http://127.0.0.1:${http.address.port}"
        val transport = UAPPHttpTransport(2_000)
        val headers = mapOf("X-Teste" to "1")
        try {
            assertEquals(UAPPResponse(200, "GET1"), transport.send(UAPPRequest("GET", "$address/", headers)))
            assertEquals(UAPPResponse(200, "POST1olá"), transport.send(UAPPRequest("POST", "$address/", headers, "olá")))
            assertEquals(UAPPResponse(429, "GET1"), transport.send(UAPPRequest("GET", "$address/erro", headers)))
        } finally {
            http.stop(0)
        }
        assertTrue(failure { transport.send(UAPPRequest("GET", "$address/", headers)) } is UAPPKitException.Transport)
    }
}
