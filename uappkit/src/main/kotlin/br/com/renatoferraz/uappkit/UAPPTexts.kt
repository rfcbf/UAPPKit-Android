package br.com.renatoferraz.uappkit

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/** Os textos do kit, os mesmos do iPhone (`scripts/gerar_textos.py`), no idioma que o app usa. */
internal object UAPPTexts {
    private const val FALLBACK = "en"
    private val languages = listOf(
        "pt-BR", "en", "de", "fr", "es", "ja", "zh-Hans", "zh-Hant", "pl", "hi", "vi", "it", "ko",
    )
    private var texts: Map<String, Map<String, String>> = emptyMap()

    /** Idioma dos textos do kit. */
    var language by mutableStateOf(FALLBACK)
        private set

    /** Idioma e região para datas e números: o do app, mesmo quando o kit não tem os textos nele. */
    var locale: Locale by mutableStateOf(Locale.ENGLISH)
        private set

    fun install(context: Context, locale: Locale) {
        if (texts.isEmpty()) {
            val json = context.assets.open("uappkit_textos.json").use { it.readBytes().decodeToString() }
            val translations = MapSerializer(String.serializer(), String.serializer())
            texts = UAPPJson.decodeFromString(MapSerializer(String.serializer(), translations), json)
        }
        this.locale = locale
        language = matching(locale)
    }

    fun matching(locale: Locale): String {
        if (locale.language == "zh") {
            val traditional = locale.script == "Hant" || (locale.script.isEmpty() && locale.country in setOf("TW", "HK", "MO"))
            return if (traditional) "zh-Hant" else "zh-Hans"
        }
        return languages.firstOrNull { Locale.forLanguageTag(it).language == locale.language } ?: FALLBACK
    }

    fun find(key: String, language: String = this.language): String? = texts[key]?.let { it[language] ?: it[FALLBACK] }

    /** Os marcadores são os do iPhone: `%@`, `%d` e `%lld`, com ou sem posição (`%1$@`). */
    fun format(text: String, arguments: List<Any>): String {
        var next = 0
        return PLACEHOLDER.replace(text) { match ->
            if (match.value == "%%") return@replace "%"
            val index = match.groupValues[1].toIntOrNull()?.minus(1) ?: next++
            arguments.getOrNull(index)?.toString() ?: match.value
        }
    }

    private val PLACEHOLDER = Regex("""%%|%(?:(\d+)\$)?(?:@|lld|d)""")
}

internal fun uappText(key: String, vararg arguments: Any): String {
    val text = UAPPTexts.find(key) ?: key
    return if (arguments.isEmpty()) text else UAPPTexts.format(text, arguments.toList())
}
