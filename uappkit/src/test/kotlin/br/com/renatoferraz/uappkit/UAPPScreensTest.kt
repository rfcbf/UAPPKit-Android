package br.com.renatoferraz.uappkit

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "pt-rBR-w411dp-h891dp")
class UAPPScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val server = FakeServer()
    private var closed = 0

    @Before
    fun setUp() {
        UAPPKit.makeTransport = { server }
        UAPPKit.scope = CoroutineScope(Dispatchers.Unconfined)
        UAPPKit.setup(app, "teste", "https://uapp.invalid/", UAPPTheme(), Locale.forLanguageTag("pt-BR"))
    }

    @After
    fun tearDown() = UAPPKit.reset()

    private fun open(screen: UAPPScreen) {
        compose.setContent { UAPPNavigation(UAPPKit.session!!.client, screen) { closed += 1 } }
        compose.waitForIdle()
    }

    private fun see(text: String) = compose.onNodeWithText(text, substring = true).assertExists()
    private fun gone(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
    private fun tap(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()
    private fun icon(label: String) = compose.onNodeWithContentDescription(label)
    private fun field(index: Int = 0) = compose.onAllNodes(hasSetTextAction())[index]
    private fun nextIntent(): Intent? = shadowOf(app as Application).nextStartedActivity

    @Test
    fun `sugestoes aparecem, filtram e pesquisam`() {
        open(UAPPScreen.FEEDBACK)
        see("Modo escuro")
        see("Erro ao salvar")
        icon("Prioridade: Grande").assertExists()
        icon("Etiqueta: visual").assertExists()
        tap("Filtrar")
        compose.onNode(hasText("Bug") and hasClickAction()).performClick().assertIsSelected()
        tap("Fechar")
        gone("Modo escuro")
        see("Bug")
        icon("Ordenar por").performClick()
        tap("Mais votados")
        icon("Pesquisar").performClick()
        field().performTextInput("zzz")
        see("Nenhuma requisição corresponde")
        icon("Pesquisar").performClick()
        see("Erro ao salvar")
        icon("Fechar").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun `voto aparece na hora e volta se o servidor recusar`() {
        open(UAPPScreen.FEEDBACK)
        icon("3 votos").performClick()
        icon("4 votos").assertExists()
        assertEquals("true", server.body(server.posts.single())["enabled"]?.jsonPrimitive?.content)
        server.answers["public-feedback-interact"] = UAPPResponse(500, "")
        icon("4 votos").performClick()
        icon("4 votos").assertExists()
        see("Não foi possível registrar a reação.")
    }

    @Test
    fun `enviar uma sugestao`() {
        UAPPKit.identify("u1", "Ana")
        open(UAPPScreen.FEEDBACK)
        icon("Enviar feedback").performClick()
        field(0).performTextInput("Oi")
        see("Use pelo menos 3 caracteres.")
        compose.onNode(hasText("Enviar") and hasClickAction()).performScrollTo().assertIsNotEnabled()
        field(0).performTextInput(" gente")
        field(1).performTextInput("Detalhe")
        tap("Bug")
        server.isOffline = true
        compose.onNode(hasText("Enviar") and hasClickAction()).performScrollTo().assertIsEnabled().performClick()
        see("Não foi possível enviar o feedback.")
        server.isOffline = false
        compose.onNode(hasText("Enviar") and hasClickAction()).performClick()
        compose.waitForIdle()
        val body = server.body(server.posts.last())
        assertEquals("Oi gente", body["title"]?.jsonPrimitive?.content)
        assertEquals("Detalhe", body["body"]?.jsonPrimitive?.content)
        assertEquals("bug", body["category"]?.jsonPrimitive?.content)
        assertEquals("Ana", body["displayName"]?.jsonPrimitive?.content)
        see("Requisição enviada")
        see("Modo escuro")
    }

    @Test
    fun `demonstracao avisa em quantos segundos publica`() {
        server.autoPublish = 5
        val model = UAPPComposeModel(UAPPKit.session!!.client)
        open(UAPPScreen.FEEDBACK)
        icon("Enviar feedback").performClick()
        field(0).performTextInput("Teste")
        compose.onNode(hasText("Enviar") and hasClickAction()).performScrollTo().performClick()
        see("será publicada em 5 segundos")
        model.send { error("vazio não envia") }
    }

    @Test
    fun `detalhe mostra os comentarios, responde e vota`() {
        open(UAPPScreen.FEEDBACK)
        tap("Modo escuro")
        see("Também quero")
        see("Resposta da equipe")
        see("Aguardando publicação")
        compose.onAllNodesWithText("Responder")[0].performScrollTo().performClick()
        see("Respondendo a Comunidade")
        field().performScrollTo().performTextInput("Eu também")
        server.answers["public-feedback-interact"] = UAPPResponse(500, "")
        icon("Enviar").performClick()
        see("Não foi possível enviar o comentário.")
        server.answers.clear()
        icon("Enviar").performClick()
        compose.waitForIdle()
        val body = server.body(server.posts.last())
        assertEquals("comment", body.action)
        assertEquals("p", body["parentCommentId"]?.jsonPrimitive?.content)
        gone("Respondendo a")
        field().performTextInput("Rascunho")
        icon("Cancelar e limpar comentário e imagens").performClick()
        gone("Rascunho")
        compose.mainClock.advanceTimeBy(10_000) // O aviso de "comentário recebido" sai da frente do último botão.
        icon("1 votos").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("r", server.body(server.posts.last())["commentId"]?.jsonPrimitive?.content)
        icon("Ver imagem").performScrollTo().performClick()
        icon("Fechar").performClick()
        icon("Voltar").performClick()
        see("Erro ao salvar")
    }

    @Test
    fun `roadmap mostra as colunas, inclusive a vazia`() {
        open(UAPPScreen.ROADMAP)
        see("Planejados")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Coluna do dono"))
        see("Nada publicado")
        icon("Enviar feedback").assertDoesNotExist()
    }

    @Test
    fun `novidades em ordem, com versoes antigas e pesquisa`() {
        open(UAPPScreen.CHANGELOG)
        see("Versão: 1.10")
        see("Build 42")
        see("Lançada em 20 de dez. de 2026")
        see("Imagem 1 de 2")
        icon("Pesquisar").performClick()
        see("Pesquisa nas versões carregadas")
        field().performTextInput("comeco de tudo")
        gone("Versão: 1.10")
        server.isOffline = true
        tap("Carregar versões anteriores")
        see("Não foi possível carregar as versões anteriores.")
        server.isOffline = false
        tap("Carregar versões anteriores")
        see("Versão: 1.0")
        gone("Carregar versões anteriores")
        compose.onNode(hasText("Versão: 1.0", substring = true) and hasClickAction()).performClick()
        see("Versão 1.0")
        icon("Voltar").performClick()
        icon("Pesquisar").performClick()
        icon("Fechar").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun `novidades vazias ou sem resultado`() {
        server.answers["changelog"] = UAPPResponse(200, """{"entries":[]}""")
        open(UAPPScreen.CHANGELOG)
        see("Tudo atualizado por aqui")
    }

    @Test
    fun `sem internet da para tentar de novo e tela escondida nao insiste`() {
        server.isOffline = true
        open(UAPPScreen.FEEDBACK)
        see("Não foi possível carregar agora.")
        server.isOffline = false
        server.answers["feedback"] = UAPPResponse(200, """{"items":[],"statuses":[]}""")
        tap("Tentar novamente")
        see("Ainda não há feedback público")
    }

    @Test
    fun `tela escondida pelo dono`() {
        server.answers["roadmap"] = UAPPResponse(403, "{}")
        open(UAPPScreen.ROADMAP)
        see("Este conteúdo não está disponível no momento.")
        gone("Tentar novamente")
    }

    @Test
    fun `sobre o app abre os enderecos, a loja, o suporte e as novidades`() {
        UAPPKit.showAbout(
            app,
            UAPPAboutConfiguration("Curta", "https://site.invalid", "https://priv.invalid", "http://inseguro.invalid", true, true),
        )
        assertEquals(UAPPScreen.ABOUT.name, nextIntent()?.getStringExtra(UAPPKitActivity.SCREEN))
        open(UAPPScreen.ABOUT)
        see("Descrição do servidor")
        icon("UAPPKit: ${UAPPKit.VERSION}").assertExists()
        gone("Termos de uso")
        fun row(text: String) = compose.onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()
        row("Avaliar o app")
        assertEquals("market://details?id=${app.packageName}", nextIntent()?.dataString)
        row("Site")
        assertEquals("https://site.invalid", nextIntent()?.dataString)
        row("Política de privacidade")
        assertEquals("https://priv.invalid", nextIntent()?.dataString)
        row("Suporte")
        tap("Cancelar")
        row("Suporte")
        tap("Problema")
        val mail = nextIntent()
        assertEquals("suporte@uapp.invalid", mail?.getStringArrayExtra(Intent.EXTRA_EMAIL)?.single())
        assertEquals("mailto:", mail?.dataString)
        shadowOf(app as Application).checkActivities(true)
        row("Suporte")
        tap("Sugestão")
        see("Escreva para suporte@uapp.invalid")
        row("Avaliar o app")
        shadowOf(app as Application).checkActivities(false)
        row("Novidades")
        see("Versão: 1.10")
        icon("Voltar").performClick()
        see("Descrição do servidor")
    }

    @Test
    fun `sobre o app abre mesmo sem internet`() {
        server.isOffline = true
        UAPPKit.showAbout(app, UAPPAboutConfiguration("Curta"))
        nextIntent()
        open(UAPPScreen.ABOUT)
        see("Curta")
        gone("Recursos")
    }

    @Test
    fun `sobre o desenvolvedor so mostra app que existe no Google Play`() {
        open(UAPPScreen.DEVELOPER)
        see("Faço apps")
        gone("Só na Apple")
        compose.onNode(hasText("No Google") and hasClickAction()).performScrollTo().performClick()
        assertEquals("https://play.invalid/g", nextIntent()?.dataString)
        compose.onNode(hasText("Conheça o UAPP") and hasClickAction()).performScrollTo().performClick()
        assertEquals("https://uapp.invalid/teste", nextIntent()?.dataString)
        compose.onNode(hasText("Instagram") and hasClickAction()).performScrollTo().performClick()
        assertEquals("https://instagram.invalid/r", nextIntent()?.dataString)
        compose.onAllNodesWithText("X").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
    }

    @Test
    fun `barra do teclado anda entre os campos e fecha`() {
        val calls = mutableListOf<String>()
        compose.setContent { UAPPThemed(UAPPTheme()) { UAPPKeyboardBar({ calls += "a" }, { calls += "p" }, { calls += "f" }) } }
        listOf("Campo anterior", "Próximo campo", "Fechar").forEach { icon(it).assertIsDisplayed().performClick() }
        assertEquals(listOf("a", "p", "f"), calls)
    }

    @Test
    fun `cada tela do kit abre a sua e a atividade sem tela se fecha`() {
        val names = listOf(UAPPKit::showFeedback, UAPPKit::showRoadmap, UAPPKit::showChangelog, UAPPKit::showDeveloperAbout).map { show ->
            show(app)
            nextIntent()?.getStringExtra(UAPPKitActivity.SCREEN)
        }
        assertEquals(listOf("FEEDBACK", "ROADMAP", "CHANGELOG", "DEVELOPER"), names)
        assertTrue(Robolectric.buildActivity(UAPPKitActivity::class.java).create().get().isFinishing)
        val intent = Intent(app, UAPPKitActivity::class.java).putExtra(UAPPKitActivity.SCREEN, "FEEDBACK")
        Robolectric.buildActivity(UAPPKitActivity::class.java, intent).use { assertTrue(!it.setup().get().isFinishing) }
    }

    @Test
    fun `funil sai no setup e a instalacao e sempre a mesma`() {
        server.isOffline = true
        UAPPKit.track(UAPPFunnelEvent.AppOpened)
        server.isOffline = false
        server.requests.clear()
        UAPPKit.setup(app, "teste")
        assertTrue(server.requests.single().url.startsWith(UAPPConfiguration.DEFAULT_HOST))
        val storage = UAPPKit.storage(app)
        assertEquals(UAPPKit.installationId(storage, "teste"), UAPPKit.installationId(storage, "teste"))
        assertTrue(UAPPKit.installationId(storage, "teste") != UAPPKit.installationId(storage, "outro"))
    }
}
