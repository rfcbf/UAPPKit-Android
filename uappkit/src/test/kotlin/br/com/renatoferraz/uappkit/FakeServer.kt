package br.com.renatoferraz.uappkit

import android.content.Context
import java.util.Locale
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.robolectric.RuntimeEnvironment

internal val app: Context get() = RuntimeEnvironment.getApplication()

internal val JsonObject.action get() = this["action"]?.jsonPrimitive?.content

/** O UAPP de mentira: devolve o que o de verdade devolveria e guarda cada pedido. */
internal class FakeServer : UAPPTransport {
    val requests = mutableListOf<UAPPRequest>()
    var isOffline = false
    var autoPublish: Int? = null
    val answers = mutableMapOf<String, UAPPResponse>()

    val posts get() = requests.filter { it.method == "POST" }
    fun body(request: UAPPRequest): JsonObject = UAPPJson.parseToJsonElement(request.body.orEmpty()).jsonObject

    private val project
        get() = """{"slug":"teste","displayName":"Teste","primaryColor":"#D9534F","publicBaseURL":"https://uapp.invalid/teste",
            "autoPublishSeconds":$autoPublish,"campoNovo":1}"""

    override suspend fun send(request: UAPPRequest): UAPPResponse {
        requests += request
        if (isOffline) throw UAPPKitException.Transport("sem internet")
        val function = request.url.substringAfterLast("/v1/").substringBefore("?")
        val resource = Regex("resource=(\\w+)").find(request.url)?.groupValues?.get(1)
        val key = resource ?: function
        if (key == "changelog" && "cursor=" in request.url) return answers["changelog-2"] ?: UAPPResponse(200, older)
        return answers[key] ?: UAPPResponse(200, default(key))
    }

    private fun default(key: String) = when (key) {
        "feedback" -> """{"project":$project,"items":[$items],"statuses":$statuses}"""
        "roadmap" -> """{"project":$project,"items":[$items],"statuses":$statuses}"""
        "comments" -> """{"project":$project,"comments":$comments}"""
        "changelog" -> """{"project":$project,"entries":$entries,"nextCursor":"c2"}"""
        "about" -> """{"project":$project,"about":$about}"""
        else -> """{"id":"novo"}"""
    }

    companion object {
        const val items = """{"id":"a","title":"Modo escuro","body":"Para usar à noite","vote_count":3,"public_comment_count":2,
            "category":"feature","priority":3,"created_at":"2026-12-01T10:00:00.123+00:00","author_name":"Ana Souza","status_id":"s1",
            "image_urls":["https://uapp.invalid/a.png"],"tags":[{"id":"t","name":"visual","color":"#112233"}]},
            {"id":"b","title":"Erro ao salvar","vote_count":9,"category":"bug","created_at":"2026-11-01T10:00:00Z","status_id":"s2",
            "viewer_voted":true},
            {"id":"c","title":"Coisa nova","vote_count":0,"category":"inventada","created_at":"2026-10-01T10:00:00Z"}"""
        const val statuses = """[{"id":"s2","key":"done","name":"Feito","position":2},{"id":"s1","key":"planned","name":"Planejado","position":1},
            {"id":"s3","key":"propria","name":"Coluna do dono","position":3,"color":"#336699"}]"""
        const val comments = """[{"id":"r","body":"Resposta da equipe","parentCommentId":"p","createdAt":"2026-12-03T10:00:00Z",
            "authorKind":"team","authorName":"Renato","likeCount":1},
            {"id":"p","body":"Também quero","createdAt":"2026-12-02T10:00:00Z","authorKind":"community"},
            {"id":"w","body":"Esperando","createdAt":"2026-12-04T10:00:00Z","authorKind":"community","moderationState":"pending"}]"""
        const val entries = """[{"title":"Um nove","slug":"v19","body_md":"Só o texto","version":"1.9","platform":"all"},
            {"title":"Um dez","slug":"v110","body_md":"","description_md":"Chegou o **modo escuro**","version":"1.10","build":"42",
            "released_at":"2026-12-20","published_at":"2026-12-21T10:00:00Z","platform":"android",
            "sections":[{"category":"fixed","body_md":"Erro ao salvar"},{"category":"new","body_md":"Tela nova"},
            {"category":"new","body_md":"Foto um","image_url":"https://uapp.invalid/1.png"},
            {"category":"improved","body_md":"Foto dois","image_url":"https://uapp.invalid/2.png"}]},
            {"title":"Só iPhone","slug":"ios","version":"3.0","platform":"ios"}]"""
        const val older = """{"entries":[{"title":"Primeira","slug":"v10","body_md":"Começo de tudo","version":"1.0"}],"nextCursor":"c2"}"""
        const val about = """{"developer_name":"Renato","support_email":"suporte@uapp.invalid","app_description":"Descrição do servidor",
            "developer_image_url":"https://uapp.invalid/r.png","developer_bio":"Faço apps","developer_bio_translations":{"en":"I make apps"},
            "about_apps":[{"name":"Só na Apple","appStoreURL":"https://apple.invalid"},
            {"name":"No Google","subtitle":"Também aqui","playStoreURL":"https://play.invalid/g","iconURL":"https://uapp.invalid/g.png"}],
            "social_links":{"instagram":"https://instagram.invalid/r","x":"http://inseguro.invalid"}}"""

        fun client(server: UAPPTransport, identity: UAPPIdentity? = null): UAPPClient {
            UAPPTexts.install(app, Locale.forLanguageTag("pt-BR"))
            return UAPPClient(UAPPConfiguration("teste", "https://uapp.invalid"), server, "instalacao", { UAPPTexts.language }, { identity })
        }
    }
}
