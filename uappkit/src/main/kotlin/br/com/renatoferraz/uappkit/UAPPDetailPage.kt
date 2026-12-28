package br.com.renatoferraz.uappkit

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UAPPDetailPage(model: UAPPDetailModel, onBack: () -> Unit) {
    val item = model.item
    UAPPPage(
        uappText("feedback.detail_title"), onBack, isRoot = false, notice = model.notice, onNoticeShown = { model.notice = null },
    ) {
        UAPPLoaded(model) {
            UAPPKeyboardArea {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.uappReadable(), Arrangement.spacedBy(16.dp)) {
                        val name = item.authorName?.ifBlank { null } ?: uappText("comments.community")
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            UAPPAvatar(name, item.authorAvatarUrl)
                            Column {
                                Text(name, fontWeight = FontWeight.SemiBold)
                                item.createdAt?.let { UAPPSmall(dayText(it)) }
                            }
                        }
                        SelectionContainer {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(item.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                item.body?.ifBlank { null }?.let { Text(it, color = uappColors.secondaryText) }
                            }
                        }
                        UAPPGallery(item.attachments)
                        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                            FlowRow(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                                UAPPBadge(statusTitle(model.status), statusColor(model.status), isFilled = true)
                                UAPPItemBadges(item)
                                UAPPCommentCount(item.commentCount)
                            }
                            UAPPVoteButton(item.voteCount, item.viewerVoted, true, model::vote)
                        }
                        HorizontalDivider(color = uappColors.separator)
                        UAPPSectionTitle(uappText("comments.title"), item.commentCount.takeIf { it > 0 }?.toString())
                        UAPPCommentComposer(model)
                        if (model.comments.isEmpty()) Text(uappText("comments.empty"), color = uappColors.secondaryText)
                        commentRows(model.comments).forEach { UAPPCommentView(it, model) }
                    }
                }
            }
        }
    }
}

@Composable
private fun UAPPSmall(text: String) = Text(text, color = uappColors.secondaryText, style = MaterialTheme.typography.bodySmall)

@Composable
private fun UAPPCommentComposer(model: UAPPDetailModel) {
    val focus = LocalFocusManager.current
    model.replyingTo?.let { UAPPSmall(uappText("comments.replying_to", it.displayName)) }
    OutlinedTextField(
        model.draft, { model.draft = it }, Modifier.fillMaxWidth(), enabled = !model.isSending,
        placeholder = { Text(uappText("comments.field")) }, minLines = 3, maxLines = 8, shape = cardShape,
    )
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        UAPPImagePicker(model.images, !model.isSending) { model.images = it }
        Spacer(Modifier.weight(1f))
        if (model.replyingTo != null || model.draft.isNotEmpty() || model.images.isNotEmpty()) {
            UAPPIconButton(UAPPIcons.Close, uappText("comments.discard_draft"), !model.isSending) {
                focus.clearFocus()
                model.discard()
            }
        }
        if (model.isSending) {
            CircularProgressIndicator(Modifier.size(24.dp))
        } else {
            UAPPIconButton(UAPPIcons.Send, uappText("common.send"), model.canSend) {
                focus.clearFocus()
                model.send()
            }
        }
    }
}

private val UAPPComment.displayName
    get() = authorName?.ifBlank { null } ?: uappText(if (authorKind == "team") "comments.team" else "comments.community")

@Composable
private fun UAPPCommentView(row: UAPPCommentRow, model: UAPPDetailModel) {
    val comment = row.comment
    Row(Modifier.padding(start = 16.dp * minOf(row.depth, 3)), Arrangement.spacedBy(12.dp)) {
        UAPPAvatar(comment.displayName, comment.authorAvatarUrl, 28.dp)
        Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(comment.displayName, Modifier.weight(1f, fill = false), fontWeight = FontWeight.SemiBold)
                if (comment.authorKind == "team" && comment.authorName != null) UAPPBadge(uappText("comments.team"), uappColors.accent)
                UAPPSmall(dayText(comment.createdAt))
            }
            SelectionContainer { Text(comment.body) }
            UAPPGallery(comment.attachments)
            if (comment.isPending) {
                UAPPSmall(uappText("comments.pending"))
            } else {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    TextButton({ model.replyingTo = comment }) { Text(uappText("comments.reply")) }
                    UAPPVoteButton(comment.likeCount, comment.viewerLiked, true) { model.vote(comment) }
                }
            }
        }
    }
}

/** As fotos de uma sugestão ou comentário; tocar abre em tela cheia. */
@Composable
internal fun UAPPGallery(urls: List<String>) {
    val safe = urls.mapNotNull(::safeUrl)
    if (safe.isEmpty()) return
    var opened by remember { mutableStateOf<String?>(null) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        safe.forEach { url ->
            AsyncImage(
                url, uappText("feedback.image.view"),
                Modifier.size(110.dp).clip(cardShape).background(uappColors.card).clickable { opened = url },
                contentScale = ContentScale.Crop,
            )
        }
    }
    opened?.let { url ->
        Dialog({ opened = null }, DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
                AsyncImage(url, uappText("feedback.image.view"), Modifier.fillMaxSize())
                UAPPIconButton(UAPPIcons.Close, uappText("navigation.close"), tint = Color.White) { opened = null }
            }
        }
    }
}

/** Escolhe a foto pela janela do Android, que não pede acesso à galeria inteira. */
@Composable
internal fun UAPPImagePicker(images: List<ByteArray>, isEnabled: Boolean, onChange: (List<ByteArray>) -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch { UAPPImages.load(resolver, uri)?.let { onChange((images + it).take(UAPPImages.LIMIT)) } }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        images.forEach { image ->
            val bitmap = remember(image) { android.graphics.BitmapFactory.decodeByteArray(image, 0, image.size)?.asImageBitmap() }
            Box(Modifier.size(64.dp).clip(cardShape).background(uappColors.card)) {
                if (bitmap != null) Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.align(Alignment.TopEnd).clip(cardShape).background(Color.Black.copy(alpha = 0.55f))) {
                    UAPPIconButton(UAPPIcons.Close, uappText("photo.remove"), isEnabled, Color.White) { onChange(images - image) }
                }
            }
        }
        if (images.size < UAPPImages.LIMIT) {
            UAPPIconButton(UAPPIcons.Image, uappText("feedback.image.attach"), isEnabled) {
                picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
            }
        }
    }
}
