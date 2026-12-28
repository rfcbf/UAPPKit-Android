package br.com.renatoferraz.uappkit

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UAPPRulesTest {
    @Before
    fun setUp() = UAPPTexts.install(app, Locale.forLanguageTag("pt-BR"))

    private fun item(id: String, title: String = id, votes: Int = 0, comments: Int = 0, day: Int = 1) =
        UAPPFeedbackItem(id, title, voteCount = votes, commentCount = comments, createdAt = Instant.parse("2026-12-0${day}T00:00:00Z"))

    @Test
    fun `ordena, filtra e pesquisa sem acento`() {
        val items = listOf(
            item("a", "Exportação", votes = 1, comments = 5, day = 1),
            item("b", votes = 9, day = 2).copy(category = UAPPFeedbackCategory.BUG, statusId = "s"),
            item("c", votes = 1, day = 3).copy(tags = listOf(UAPPFeedbackTag("t", "Relógio"))),
        )
        fun ids(filter: UAPPFeedbackFilter) = filter.apply(items).joinToString("") { it.id }
        assertEquals("cba", ids(UAPPFeedbackFilter()))
        assertEquals("bca", ids(UAPPFeedbackFilter(sort = UAPPFeedbackSort.VOTES)))
        assertEquals("acb", ids(UAPPFeedbackFilter(sort = UAPPFeedbackSort.COMMENTS)))
        assertEquals("a", ids(UAPPFeedbackFilter(" exportacao ")))
        assertEquals("c", ids(UAPPFeedbackFilter("RELOGIO")))
        assertEquals("b", ids(UAPPFeedbackFilter(category = UAPPFeedbackCategory.BUG)))
        assertEquals("b", ids(UAPPFeedbackFilter(statusId = "s")))
    }

    @Test
    fun `voto muda a conta uma vez so e nunca fica negativo`() {
        assertEquals(1, item("a").voting(true).voteCount)
        assertEquals(1, item("a").voting(true).voting(true).voteCount)
        assertEquals(0, item("a").copy(viewerVoted = true).voting(false).voteCount)
    }

    @Test
    fun `respostas vem depois do comentario e o circulo nao some`() {
        fun comment(id: String, parent: String?) = UAPPComment(id, id, parent, createdAt = Instant.EPOCH)
        val rows = commentRows(
            listOf(
                comment("neta", "filha"), comment("filha", "mae"), comment("mae", null), comment("orfa", "sumiu"),
                comment("x", "y"), comment("y", "x"),
            ),
        )
        assertEquals("mae0 filha1 neta2 orfa0 x0 y1", rows.joinToString(" ") { it.comment.id + it.depth })
    }

    @Test
    fun `versoes comparam pelo numero`() {
        assertTrue(compareVersions("1.10", "1.9") > 0)
        assertTrue(compareVersions("1.0", "1.0.1") < 0)
        assertTrue(compareVersions("1.a", "1.b") < 0)
        assertEquals(0, compareVersions("2", "2"))
        fun entry(slug: String, version: String?, date: String? = null, build: String? = null) =
            UAPPChangelogEntry(slug, slug, version = version, releasedAt = date, build = build)
        val sorted = newestFirst(
            listOf(entry("a", "1.9"), entry("b", "1.10", "2026-01-01"), entry("c", "1.10", "2026-02-01", "9"), entry("d", "1.10", "2026-02-01", "10")),
        )
        assertEquals("dcba", sorted.joinToString("") { it.slug })
    }

    @Test
    fun `datas, enderecos e status`() {
        assertEquals("20 de dez. de 2026", releaseDate("2026-12-20"))
        assertEquals("em breve", releaseDate("em breve"))
        assertEquals("1 de dez. de 2026", dayText(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC))
        assertNull(safeUrl("http://a.com"))
        assertNull(safeUrl("javascript:alert(1)"))
        assertNull(safeUrl(null))
        assertEquals("https://a.com", safeUrl(" https://a.com "))
        assertEquals("Sem status", statusTitle(null))
        assertEquals("Concluídos", statusTitle(UAPPStatus("1", "done", "x", 1)))
        assertEquals("Coluna", statusTitle(UAPPStatus("1", "propria", "Coluna", 1)))
        assertNull(UAPPChangelogSection(body = "", rawImageUrl = "http://a.com/x.png").imageUrl)
    }

    @Test
    fun `email de suporte ja vai com os dados do aparelho`() {
        val mail = UAPPSupportMail.make("s@a.b", UAPPAppInfo("App", "1.2", "7"), UAPPSupportTopic.PROBLEM, "Android 16", "Pixel")
        assertEquals("[App] [Problema] - ", mail.subject)
        assertTrue("App: App 1.2 (7)" in mail.body && "Sistema: Android 16" in mail.body && "Aparelho: Pixel" in mail.body)
        assertEquals("1.2", UAPPAppInfo("App", "1.2", "1.2").versionText)
        assertNull(UAPPAppInfo("App", null, "1").versionText)
        assertNull(UAPPSupportMail.address("sem arroba"))
        assertNull(UAPPSupportMail.address("a b@c"))
    }

    @Test
    fun `textos no idioma do app e em ingles quando falta`() {
        fun language(tag: String) = UAPPTexts.matching(Locale.forLanguageTag(tag))
        assertEquals("pt-BR", language("pt-PT"))
        assertEquals("de", language("de-AT"))
        assertEquals("en", language("ru"))
        assertEquals("zh-Hant", language("zh-TW"))
        assertEquals("zh-Hant", language("zh-Hant-CN"))
        assertEquals("zh-Hans", language("zh-CN"))
        assertEquals("Search", UAPPTexts.find("common.search", "it"))
        assertEquals("chave.inexistente", uappText("chave.inexistente"))
        assertEquals("Imagem 1 de 3", uappText("changelog.image_page", 1, 3))
        assertEquals("b a 100% %@", UAPPTexts.format("%2\$@ %1\$@ 100%% %3\$@", listOf("a", "b")).replace("%3\$@", "%@"))
    }

    @Test
    fun `markdown vira texto com estilo e link inseguro vira so texto`() {
        val text = uappMarkdown("## Título\r\n- **um** e *dois*\n1) `três` [site](https://a.com) [ruim](http://a.com) __quatro__")
        assertEquals("Título\n• um e dois\n1. três site ruim quatro", text.text)
        assertEquals(1, text.getLinkAnnotations(0, text.length).size)
        assertEquals(3, text.spanStyles.count { it.item.fontWeight == FontWeight.Bold })
        assertTrue(isList("- um") && isList("1) um") && !isList("um - dois"))
        assertEquals("2 * 3 * 4", uappMarkdown("2 * 3 * 4").text)
    }

    @Test
    fun `cores do app, do projeto e do kit, nessa ordem`() {
        val theme = UAPPTheme(UAPPTheme.Palette(accent = Color.Red), UAPPTheme.Palette(cardBackground = Color.Blue))
        assertEquals(Color.Red, theme.colors(false, Color.Green).accent)
        assertEquals(Color.Green, theme.colors(true, Color.Green).accent)
        assertEquals(Color.Blue, theme.colors(true, null).card)
        assertEquals(UAPPColors.dark.accent, theme.colors(true, null).accent)
        assertEquals(Color.Black, textOn(Color.Yellow))
        val green = Color(0xFF2B6E4D)
        assertEquals(green, theme.copy(light = UAPPTheme.Palette()).colors(false, green).accent)
        assertTrue(UAPPTheme().colors(true, green).accent.luminance() > green.luminance())
        assertEquals(Color.White, textOn(Color(0xFF202060)))
        assertEquals(Color(0xFFD9534F), hexColor("#D9534F"))
        assertNull(hexColor("vermelho"))
        assertNull(hexColor("zzzzzz"))
        listOf("reviewing", "planned", "in_progress", "in_test", "delivered", "outro").map { statusColor(UAPPStatus("1", it, it, 1)) }
            .let { assertEquals(6, it.toSet().size) }
    }

    @Test
    fun `foto fica dentro do limite`() = runTest {
        val random = Random(1)
        val noise = Bitmap.createBitmap(IntArray(2000 * 1000) { AndroidColor.rgb(random.nextInt(256), random.nextInt(256), random.nextInt(256)) }, 2000, 1000, Bitmap.Config.ARGB_8888)
        val file = File(app.cacheDir, "foto.png")
        file.outputStream().use { noise.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val bytes = UAPPImages.load(app.contentResolver, Uri.fromFile(file))
        assertNotNull(bytes)
        assertTrue(bytes!!.size <= 512 * 1024)
        assertTrue(BitmapFactory.decodeByteArray(bytes, 0, bytes.size).width <= 1600)
        assertNull(UAPPImages.compress(noise, 10))
        assertNull(UAPPImages.load(app.contentResolver, Uri.fromFile(File(app.cacheDir, "nada.png"))))
        file.delete()
    }
}
