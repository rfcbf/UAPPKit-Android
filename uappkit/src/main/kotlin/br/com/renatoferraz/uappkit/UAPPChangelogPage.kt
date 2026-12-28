package br.com.renatoferraz.uappkit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

@Composable
internal fun UAPPChangelogPage(model: UAPPChangelogModel, isRoot: Boolean, onBack: () -> Unit, onOpen: (String) -> Unit) {
    var searches by rememberSaveable { mutableStateOf(false) }
    val stopSearch = {
        searches = false
        model.query = ""
    }
    BackHandler(searches, stopSearch)
    UAPPPage(
        uappText("screen.changelog"), onBack, isRoot, model.notice, { model.notice = null },
        actions = {
            if (model.load == UAPPLoad.READY) {
                UAPPIconButton(UAPPIcons.Search, uappText("common.search")) { if (searches) stopSearch() else searches = true }
            }
        },
    ) {
        UAPPLoaded(model) {
            UAPPKeyboardArea {
                Column(Modifier.align(Alignment.TopCenter).uappReadable()) {
                    if (searches) {
                        UAPPSearchField(model.query, uappText("changelog.search")) { model.query = it }
                        if (model.nextCursor != null) {
                            Text(
                                uappText("changelog.search_scope"), Modifier.padding(horizontal = 20.dp),
                                uappColors.secondaryText, style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    UAPPChangelogList(model, onOpen)
                }
            }
        }
    }
}

@Composable
private fun UAPPChangelogList(model: UAPPChangelogModel, onOpen: (String) -> Unit) {
    val visible = model.visible
    when {
        model.entries.isEmpty() && model.nextCursor == null -> UAPPMessage(
            R.drawable.uapp_mascot_empty_changelog, uappText("changelog.empty.title"), uappText("changelog.empty.message"),
        )
        visible.isEmpty() && model.nextCursor == null ->
            UAPPMessage(R.drawable.uapp_mascot_empty_changelog, uappText("changelog.no_results"))
        else -> LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(visible, { it.slug }) { entry ->
                UAPPCard(onClick = { onOpen(entry.slug) }) { UAPPChangelogContent(entry, maxLines = 3) }
            }
            if (model.nextCursor != null) {
                item("mais") {
                    Box(Modifier.fillMaxWidth(), Alignment.Center) {
                        if (model.isLoadingMore) {
                            CircularProgressIndicator()
                        } else {
                            OutlinedButton(model::loadMore) { Text(uappText("changelog.load_older")) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun UAPPChangelogEntryPage(entry: UAPPChangelogEntry, onBack: () -> Unit) {
    val title = entry.version?.let { uappText("changelog.detail_title", it) } ?: entry.title
    UAPPPage(title, onBack, isRoot = false) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SelectionContainer(Modifier.uappReadable()) { Column { UAPPChangelogContent(entry, Int.MAX_VALUE) } }
        }
    }
}

@Composable
private fun UAPPChangelogContent(entry: UAPPChangelogEntry, maxLines: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                entry.version?.let { uappText("changelog.version", it) } ?: entry.title,
                color = uappColors.accent, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            )
            val lines = listOfNotNull(
                entry.build?.let { uappText("changelog.build", it) },
                entry.releasedAt?.let { uappText("changelog.released", releaseDate(it)) },
            )
            lines.forEach { Text(it, color = uappColors.secondaryText, style = MaterialTheme.typography.bodySmall) }
        }
        if (entry.summary.isNotBlank()) UAPPMarkdownText(entry.summary, maxLines)
        UAPPChangelogImages(entry.orderedSections.filter { it.imageUrl != null }, maxLines)
        entry.textSections.groupBy { it.category }.toSortedMap().forEach { (category, sections) ->
            UAPPCategoryTitle(category)
            sections.forEach { section ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isList(section.body)) Text("•", color = uappColors.accent)
                    UAPPMarkdownText(section.body, maxLines)
                }
            }
        }
    }
}

@Composable
private fun UAPPMarkdownText(text: String, maxLines: Int) {
    Text(remember(text) { uappMarkdown(text) }, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

private val UAPPChangelogCategory.icon: ImageVector
    get() = when (this) {
        UAPPChangelogCategory.NEW -> UAPPIcons.Star
        UAPPChangelogCategory.IMPROVED -> UAPPIcons.Vote
        UAPPChangelogCategory.FIXED -> UAPPIcons.Wrench
        UAPPChangelogCategory.SECURITY -> UAPPIcons.Lock
    }

@Composable
private fun UAPPCategoryTitle(category: UAPPChangelogCategory) =
    UAPPBadge(uappText("category.${category.key}"), uappColors.accent, icon = category.icon)

/** Fotos da versão: uma por vez, passando para o lado, cada uma com o próprio texto embaixo. */
@Composable
private fun UAPPChangelogImages(sections: List<UAPPChangelogSection>, maxLines: Int) {
    if (sections.isEmpty()) return
    val pager = rememberPagerState { sections.size }
    HorizontalPager(pager, pageSpacing = 12.dp, verticalAlignment = Alignment.Top) { index ->
        val section = sections[index]
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AsyncImage(
                section.imageUrl, uappMarkdown(section.body).text,
                Modifier.fillMaxWidth().aspectRatio(40f / 21f).clip(cardShape).background(uappColors.secondaryText.copy(alpha = 0.08f)),
                contentScale = ContentScale.Fit,
            )
            UAPPCategoryTitle(section.category)
            UAPPMarkdownText(section.body, maxLines)
        }
    }
    if (sections.size > 1) {
        Text(
            uappText("changelog.image_page", pager.currentPage + 1, sections.size),
            color = uappColors.secondaryText, style = MaterialTheme.typography.bodySmall,
        )
    }
}
