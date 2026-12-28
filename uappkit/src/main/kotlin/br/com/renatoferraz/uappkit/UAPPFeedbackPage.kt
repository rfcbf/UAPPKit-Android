package br.com.renatoferraz.uappkit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun UAPPFeedbackPage(model: UAPPFeedbackModel, onBack: () -> Unit, onOpen: (String) -> Unit, onNew: () -> Unit) {
    var searches by rememberSaveable { mutableStateOf(false) }
    val stopSearch = {
        searches = false
        model.filter = model.filter.copy(query = "")
    }
    BackHandler(searches, stopSearch)
    UAPPPage(
        uappText(if (model.isRoadmap) "screen.roadmap" else "screen.feedback"), onBack, isRoot = true,
        notice = model.notice, onNoticeShown = { model.notice = null },
        actions = {
            if (model.load == UAPPLoad.READY) {
                UAPPIconButton(UAPPIcons.Search, uappText("common.search")) { if (searches) stopSearch() else searches = true }
            }
        },
        floating = {
            if (!model.isRoadmap && model.load == UAPPLoad.READY) {
                FloatingActionButton(onNew, containerColor = uappColors.accent, contentColor = uappColors.onAccent) {
                    Icon(UAPPIcons.Edit, uappText("feedback.send"))
                }
            }
        },
    ) {
        UAPPLoaded(model) {
            UAPPKeyboardArea {
                Column(Modifier.align(Alignment.TopCenter).uappReadable()) {
                    if (searches) UAPPSearchField(model.filter.query, uappText("common.search")) { model.filter = model.filter.copy(query = it) }
                    UAPPFilterBar(model.filter, model.statuses) { model.filter = it }
                    UAPPFeedbackList(model, onOpen)
                }
            }
        }
    }
}

@Composable
private fun UAPPFeedbackList(model: UAPPFeedbackModel, onOpen: (String) -> Unit) {
    val visible = model.visible
    when {
        model.items.isEmpty() -> UAPPMessage(
            R.drawable.uapp_mascot_empty_feedback, uappText("feedback.empty.title"), uappText("feedback.empty.message"),
        )
        visible.isEmpty() -> UAPPMessage(R.drawable.uapp_mascot_empty_feedback, uappText("feedback.filter.empty"))
        else -> LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (model.isRoadmap) {
                model.columns.forEach { column ->
                    item(column.status.id) { Box(Modifier.padding(top = 12.dp)) { UAPPSectionTitle(statusTitle(column.status), "${column.items.size}") } }
                    if (column.items.isEmpty()) {
                        item("${column.status.id}-vazio") { Text(uappText("roadmap.empty"), color = uappColors.secondaryText) }
                    }
                    cards(model, column.items, onOpen)
                }
            } else {
                cards(model, visible, onOpen)
            }
        }
    }
}

private fun LazyListScope.cards(model: UAPPFeedbackModel, items: List<UAPPFeedbackItem>, onOpen: (String) -> Unit) {
    items(items, { it.id }) { item ->
        val status = model.statuses.firstOrNull { it.id == item.statusId }
        UAPPFeedbackCard(item, status, model.isRoadmap, item.id !in model.votingIds, { model.vote(item.id) }) { onOpen(item.id) }
    }
}

internal val UAPPFeedbackCategory?.icon: ImageVector
    get() = when (this) {
        UAPPFeedbackCategory.BUG -> UAPPIcons.Bug
        UAPPFeedbackCategory.FEATURE -> UAPPIcons.Star
        UAPPFeedbackCategory.IMPROVEMENT -> UAPPIcons.Wrench
        UAPPFeedbackCategory.QUESTION, null -> UAPPIcons.Question
    }

internal val UAPPFeedbackCategory?.color: Color
    get() = when (this) {
        UAPPFeedbackCategory.BUG -> Color(0xFFD92D20)
        UAPPFeedbackCategory.FEATURE -> Color(0xFF5856D6)
        UAPPFeedbackCategory.IMPROVEMENT -> Color(0xFF16808A)
        UAPPFeedbackCategory.QUESTION -> Color(0xFFD96B00)
        null -> Color(0xFF7A7A80)
    }

internal val UAPPFeedbackCategory?.title: String
    get() = uappText("category.${this?.key ?: "unset"}")

internal fun statusColor(status: UAPPStatus?): Color = hexColor(status?.color) ?: when (status?.key) {
    "reviewing" -> Color(0xFF7D591F)
    "planned" -> Color(0xFF525CA1)
    "in_progress" -> Color(0xFF2966A6)
    "in_test" -> Color(0xFF854A94)
    "shipped", "delivered", "done" -> Color(0xFF2B6E4D)
    else -> Color(0xFF616B75)
}

private val priorities = listOf(
    "low" to Color(0xFF7A7A80), "medium" to Color(0xFF2A6FDB), "high" to Color(0xFFB58900),
    "veryHigh" to Color(0xFFD96B00), "important" to Color(0xFF8E44AD), "urgent" to Color(0xFFD92D20),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UAPPFeedbackCard(
    item: UAPPFeedbackItem, status: UAPPStatus?, isRoadmap: Boolean, canVote: Boolean, onVote: () -> Unit, onOpen: () -> Unit,
) {
    UAPPCard(onClick = onOpen) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (isRoadmap) UAPPBadge(item.category.title, item.category.color, icon = item.category.icon) else UAPPAuthor(item)
            }
            UAPPVoteButton(item.voteCount, item.viewerVoted, canVote, onVote)
        }
        Spacer(Modifier.height(10.dp))
        Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        item.body?.ifBlank { null }?.let {
            Text(it, color = uappColors.secondaryText, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isRoadmap) UAPPBadge(statusTitle(status), statusColor(status), isFilled = true)
            UAPPItemBadges(item)
            if (!isRoadmap) UAPPCommentCount(item.commentCount)
        }
        if (isRoadmap) UAPPAuthor(item)
    }
}

/** Prioridade e etiquetas, com o nome por extenso para o leitor de tela. */
@Composable
internal fun UAPPItemBadges(item: UAPPFeedbackItem) {
    if (item.priority > 0) {
        val (key, color) = priorities[minOf(item.priority, priorities.size) - 1]
        val title = uappText("priority.$key")
        UAPPBadge(title, color, label = uappText("feedback.priority_accessibility", title))
    }
    item.tags.forEach { tag ->
        UAPPBadge(tag.name, hexColor(tag.color) ?: uappColors.secondaryText, label = uappText("feedback.tag_accessibility", tag.name))
    }
}

@Composable
private fun UAPPAuthor(item: UAPPFeedbackItem) {
    val name = item.authorName?.ifBlank { null } ?: uappText("comments.community")
    Row(Modifier.padding(top = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        UAPPAvatar(name, item.authorAvatarUrl, 28.dp)
        Text(name, color = uappColors.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun UAPPCommentCount(count: Int) {
    Row(
        Modifier.heightIn(min = 26.dp).clearAndSetSemantics { contentDescription = uappText("feedback.comments_count", count) },
        Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
    ) {
        Icon(UAPPIcons.Comment, null, Modifier.size(16.dp), uappColors.secondaryText)
        Text("$count", color = uappColors.secondaryText, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun UAPPVoteButton(count: Int, isVoted: Boolean, isEnabled: Boolean, onVote: () -> Unit) {
    val label = uappText("feedback.votes_count", count)
    Surface(
        onVote,
        Modifier.semantics {
            contentDescription = label
            role = Role.Button
            selected = isVoted
        },
        enabled = isEnabled,
        shape = cardShape,
        color = if (isVoted) uappColors.accent else uappColors.accent.copy(alpha = 0.1f),
        contentColor = if (isVoted) uappColors.onAccent else uappColors.accent,
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp).clearAndSetSemantics {}, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Icon(UAPPIcons.Vote, null, Modifier.size(18.dp))
            Text("$count", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun UAPPSearchField(query: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        query, onChange, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        placeholder = { Text(label) }, singleLine = true, shape = cardShape,
        leadingIcon = { Icon(UAPPIcons.Search, null, tint = uappColors.accent) },
    )
}

@Composable
private fun UAPPFilterBar(filter: UAPPFeedbackFilter, statuses: List<UAPPStatus>, onChange: (UAPPFeedbackFilter) -> Unit) {
    var picksFilter by rememberSaveable { mutableStateOf(false) }
    var picksSort by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            TextButton({ picksFilter = true }) {
                Icon(UAPPIcons.Filter, null, Modifier.padding(end = 6.dp).size(18.dp))
                Text(uappText("feedback.filter.title"))
            }
            Box {
                TextButton({ picksSort = true }, Modifier.semantics { contentDescription = uappText("feedback.sort.title") }) {
                    Icon(UAPPIcons.Sort, null, Modifier.padding(end = 6.dp).size(18.dp))
                    Text(filter.sort.title)
                }
                DropdownMenu(picksSort, { picksSort = false }) {
                    UAPPFeedbackSort.entries.forEach { sort ->
                        DropdownMenuItem({ Text(sort.title) }, {
                            picksSort = false
                            onChange(filter.copy(sort = sort))
                        }, trailingIcon = { if (sort == filter.sort) Icon(UAPPIcons.Check, null) })
                    }
                }
            }
        }
        if (filter.isActive) {
            val names = listOfNotNull(
                filter.category?.title, statuses.firstOrNull { it.id == filter.statusId }?.let { statusTitle(it) },
            )
            Text(names.joinToString(" · "), Modifier.padding(start = 12.dp, bottom = 8.dp), uappColors.secondaryText)
        }
    }
    if (picksFilter) UAPPFilterSheet(filter, statuses, onChange) { picksFilter = false }
}

/** Os status vêm do servidor, então a escolha é numa folha, e não num menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UAPPFilterSheet(
    filter: UAPPFeedbackFilter, statuses: List<UAPPStatus>, onChange: (UAPPFeedbackFilter) -> Unit, onClose: () -> Unit,
) {
    ModalBottomSheet(onClose, containerColor = uappColors.background, contentColor = uappColors.text) {
        UAPPFilterOptions(filter, statuses, onChange, onClose)
    }
}

@Composable
internal fun UAPPFilterOptions(
    filter: UAPPFeedbackFilter, statuses: List<UAPPStatus>, onChange: (UAPPFeedbackFilter) -> Unit, onClose: () -> Unit,
) {
    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            TextButton({ onChange(filter.copy(category = null, statusId = null)) }, enabled = filter.isActive) {
                Text(uappText("feedback.filter.clear"))
            }
            TextButton(onClose) { Text(uappText("navigation.close")) }
        }
        UAPPSectionTitle(uappText("feedback.field.type"))
        UAPPOption(uappText("feedback.filter.all_categories"), filter.category == null) { onChange(filter.copy(category = null)) }
        UAPPFeedbackCategory.entries.forEach { category ->
            UAPPOption(category.title, filter.category == category) { onChange(filter.copy(category = category)) }
        }
        Spacer(Modifier.height(16.dp))
        UAPPSectionTitle(uappText("feedback.filter.status"))
        UAPPOption(uappText("feedback.filter.all_statuses"), filter.statusId == null) { onChange(filter.copy(statusId = null)) }
        statuses.forEach { status ->
            UAPPOption(statusTitle(status), filter.statusId == status.id) { onChange(filter.copy(statusId = status.id)) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun UAPPOption(title: String, isSelected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.RadioButton, onClick = onSelect)
            .semantics { selected = isSelected },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f))
        if (isSelected) Icon(UAPPIcons.Check, null, tint = uappColors.accent)
    }
    HorizontalDivider(color = uappColors.separator)
}
