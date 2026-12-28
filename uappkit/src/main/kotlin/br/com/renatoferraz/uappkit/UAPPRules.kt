package br.com.renatoferraz.uappkit

import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle

internal enum class UAPPFeedbackSort(val key: String) {
    NEWEST("newest"), VOTES("votes"), COMMENTS("comments");

    val title get() = uappText("feedback.sort.$key")
}

/** Pesquisa sem diferenciar maiúsculas nem acentos. */
internal fun String.uappContains(query: String): Boolean {
    fun plain(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()
    return plain(this).contains(plain(query))
}

internal data class UAPPFeedbackFilter(
    val query: String = "",
    val category: UAPPFeedbackCategory? = null,
    val statusId: String? = null,
    val sort: UAPPFeedbackSort = UAPPFeedbackSort.NEWEST,
) {
    val isActive get() = category != null || statusId != null

    fun apply(items: List<UAPPFeedbackItem>): List<UAPPFeedbackItem> {
        val text = query.trim()
        val newest = compareByDescending<UAPPFeedbackItem> { it.createdAt ?: Instant.MIN }.thenBy { it.id }
        val order = when (sort) {
            UAPPFeedbackSort.NEWEST -> newest
            UAPPFeedbackSort.VOTES -> compareByDescending<UAPPFeedbackItem> { it.voteCount }.then(newest)
            UAPPFeedbackSort.COMMENTS -> compareByDescending<UAPPFeedbackItem> { it.commentCount }.then(newest)
        }
        return items
            .filter { category == null || it.category == category }
            .filter { statusId == null || it.statusId == statusId }
            .filter { item ->
                text.isEmpty() || (listOf(item.title, item.body.orEmpty()) + item.tags.map { it.name }).any { it.uappContains(text) }
            }
            .sortedWith(order)
    }
}

internal data class UAPPCommentRow(val comment: UAPPComment, val depth: Int)

/** Cada comentário seguido das respostas. Resposta órfã ou em círculo continua aparecendo. */
internal fun commentRows(comments: List<UAPPComment>): List<UAPPCommentRow> {
    val ids = comments.map { it.id }.toSet()
    val children = comments.groupBy { it.parentCommentId }
    val seen = mutableSetOf<String>()
    val result = mutableListOf<UAPPCommentRow>()
    fun append(root: UAPPComment) {
        val stack = ArrayDeque(listOf(UAPPCommentRow(root, 0)))
        while (stack.isNotEmpty()) {
            val row = stack.removeLast()
            if (!seen.add(row.comment.id)) continue
            result += row
            children[row.comment.id].orEmpty().asReversed().forEach { stack.addLast(UAPPCommentRow(it, row.depth + 1)) }
        }
    }
    comments.filter { it.parentCommentId == null || it.parentCommentId !in ids }.forEach(::append)
    comments.forEach { if (it.id !in seen) append(it) }
    return result
}

internal fun statusTitle(status: UAPPStatus?): String {
    if (status == null) return uappText("feedback.status.none")
    return UAPPTexts.find("status.${if (status.key == "done") "shipped" else status.key}") ?: status.name
}

/** Compara "1.10" com "1.9" pelo número, e não pela letra. */
internal fun compareVersions(first: String, second: String): Int {
    val parts = Regex("\\d+|\\D+")
    val left = parts.findAll(first).map { it.value }.toList()
    val right = parts.findAll(second).map { it.value }.toList()
    for (index in 0 until minOf(left.size, right.size)) {
        val a = left[index].toBigIntegerOrNull()
        val b = right[index].toBigIntegerOrNull()
        val order = if (a != null && b != null) a.compareTo(b) else left[index].compareTo(right[index])
        if (order != 0) return order
    }
    return left.size.compareTo(right.size)
}

internal fun newestFirst(entries: List<UAPPChangelogEntry>): List<UAPPChangelogEntry> = entries.sortedWith(
    Comparator<UAPPChangelogEntry> { a, b -> compareVersions(b.version.orEmpty(), a.version.orEmpty()) }
        .thenByDescending { it.releasedAt.orEmpty() }
        .thenByDescending { it.publishedAt ?: Instant.MIN }
        .then { a, b -> compareVersions(b.build.orEmpty(), a.build.orEmpty()) },
)

internal val UAPPChangelogEntry.summary get() = description ?: body

internal val UAPPChangelogEntry.orderedSections: List<UAPPChangelogSection>
    get() = sections.withIndex().sortedBy { it.value.position ?: it.index }.map { it.value }

/** Sem descrição própria, o texto inteiro já aparece no resumo: repetir os itens seria dizer duas vezes. */
internal val UAPPChangelogEntry.textSections: List<UAPPChangelogSection>
    get() = if (description == null) emptyList() else orderedSections.filter { it.imageUrl == null }

internal fun UAPPChangelogEntry.matches(query: String): Boolean {
    val text = query.trim()
    return text.isEmpty() || (listOf(title, version.orEmpty(), summary, body) + sections.map { it.body }).any { it.uappContains(text) }
}

private val mediumDate get() = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(UAPPTexts.locale)

internal fun releaseDate(value: String): String = try {
    mediumDate.format(LocalDate.parse(value))
} catch (_: DateTimeParseException) {
    value
}

internal fun dayText(date: Instant, zone: ZoneId = ZoneId.systemDefault()): String = mediumDate.format(date.atZone(zone))

/** O endereço do servidor só abre se for seguro (`https`). */
internal fun safeUrl(value: String?): String? = value?.trim()?.takeIf { it.startsWith("https://") && it.length > 8 }

internal enum class UAPPSupportTopic(val key: String) {
    QUESTION("question"), PROBLEM("problem"), SUGGESTION("suggestion");

    val title get() = uappText("support.topic.$key")
}

internal data class UAPPAppInfo(val name: String, val version: String?, val build: String?) {
    val versionText get() = version?.ifBlank { null }?.let { if (build.isNullOrBlank() || build == it) it else "$it ($build)" }
}

/** O e-mail de suporte já sai com o app, a versão, o sistema e o aparelho. */
internal data class UAPPSupportMail(val address: String, val subject: String, val body: String) {
    companion object {
        fun address(value: String?): String? = value?.trim()?.takeIf { "@" in it && ' ' !in it }

        fun make(address: String, app: UAPPAppInfo, topic: UAPPSupportTopic, system: String, device: String) =
            UAPPSupportMail(
                address,
                "[${app.name}] [${topic.title}] - ",
                listOf(
                    "", "", "----------",
                    uappText("support.mail.hint"),
                    "${uappText("support.mail.app")}: ${listOfNotNull(app.name, app.versionText).joinToString(" ")}",
                    "${uappText("support.mail.system")}: $system",
                    "${uappText("support.mail.device")}: $device",
                    "${uappText("support.mail.language")}: ${UAPPTexts.language}",
                ).joinToString("\r\n"),
            )
    }
}
