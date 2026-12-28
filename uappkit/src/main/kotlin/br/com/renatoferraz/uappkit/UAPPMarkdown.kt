package br.com.renatoferraz.uappkit

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle

private val heading = Regex("""^#{1,6}[ \t]+""")
private val bullet = Regex("""^([ \t]*)[-+*][ \t]+""")
private val numbered = Regex("""^([ \t]*)(\d+)\)[ \t]+""")
private val inline = Regex("""\*\*(.+?)\*\*|__(.+?)__|`([^`]+)`|\[([^\]]+)]\(([^)\s]+)\)|\*([^*\s](?:[^*]*[^*\s])?)\*""")

/** O texto já é uma lista? Então não ganha outro marcador na frente. */
internal fun isList(text: String) = bullet.containsMatchIn(text) || numbered.containsMatchIn(text)

/** O pouco de Markdown que as novidades usam: título, lista, negrito, itálico, código e link. */
internal fun uappMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    text.replace("\r\n", "\n").replace('\r', '\n').split('\n').forEachIndexed { index, line ->
        if (index > 0) append('\n')
        val content = heading.replace(line, "").let { bullet.replace(it, "$1• ") }.let { numbered.replace(it, "$1$2. ") }
        if (heading.containsMatchIn(line)) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendInline(content) }
        } else {
            appendInline(content)
        }
    }
}

private fun AnnotatedString.Builder.appendInline(text: String) {
    var position = 0
    inline.findAll(text).forEach { match ->
        append(text, position, match.range.first)
        position = match.range.last + 1
        val (bold, underlined, code, label, url, italic) = match.destructured
        val link = safeUrl(url)
        when {
            bold.isNotEmpty() || underlined.isNotEmpty() ->
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendInline(bold + underlined) }
            code.isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(code) }
            italic.isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { appendInline(italic) }
            link == null -> append(label)
            else -> withLink(
                LinkAnnotation.Url(link, TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))),
            ) { append(label) }
        }
    }
    append(text, position, text.length)
}
