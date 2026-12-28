package br.com.renatoferraz.uappkit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun UAPPComposePage(model: UAPPComposeModel, onBack: () -> Unit, onSent: () -> Unit) {
    val focus = LocalFocusManager.current
    UAPPPage(uappText("feedback.new_title"), onBack, isRoot = false) {
        UAPPKeyboardArea {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.uappReadable(640.dp), Arrangement.spacedBy(12.dp)) {
                    Text(uappText("feedback.compose.intro"), color = uappColors.secondaryText)
                    UAPPSectionTitle(uappText("feedback.field.type"))
                    UAPPFeedbackCategory.entries.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { category ->
                                UAPPCategoryChip(category, category == model.category, Modifier.weight(1f)) { model.category = category }
                            }
                        }
                    }
                    UAPPSectionTitle(uappText("feedback.field.title"))
                    val titleLabel = uappText("feedback.field.title")
                    OutlinedTextField(
                        model.title, { model.title = it.take(200) },
                        Modifier.fillMaxWidth().semantics { contentDescription = titleLabel },
                        enabled = !model.isSending, singleLine = true, shape = cardShape,
                        placeholder = { Text(uappText("feedback.compose.title_placeholder")) },
                    )
                    if (model.title.isNotEmpty() && model.isTitleShort) UAPPHint("feedback.compose.title_hint")
                    UAPPSectionTitle(uappText("feedback.field.description"), uappText("feedback.compose.optional"))
                    val detailsLabel = uappText("feedback.field.description")
                    OutlinedTextField(
                        model.details, { model.details = it },
                        Modifier.fillMaxWidth().semantics { contentDescription = detailsLabel },
                        enabled = !model.isSending, minLines = 5, shape = cardShape,
                        placeholder = { Text(uappText("feedback.compose.description_placeholder")) },
                    )
                    UAPPSectionTitle(uappText("feedback.compose.attachments"), "${model.images.size}/${UAPPImages.LIMIT}")
                    UAPPImagePicker(model.images, !model.isSending) { model.images = it }
                    UAPPHint("feedback.compose.attachments_hint")
                    // O erro fica junto do botão: um aviso embaixo cobriria justamente o Enviar.
                    if (model.hasFailed) {
                        Text(
                            uappText("feedback.submit_error"), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            MaterialTheme.colorScheme.error,
                        )
                    }
                    Button(
                        {
                            focus.clearFocus()
                            model.send(onSent)
                        },
                        Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = model.canSend, shape = cardShape,
                    ) {
                        if (model.isSending) {
                            CircularProgressIndicator(Modifier.size(20.dp))
                        } else {
                            Icon(UAPPIcons.Send, null, Modifier.padding(end = 8.dp).size(18.dp))
                            Text(uappText("common.send"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UAPPHint(key: String) = Text(uappText(key), color = uappColors.secondaryText, style = MaterialTheme.typography.bodySmall)

@Composable
private fun UAPPCategoryChip(category: UAPPFeedbackCategory, isSelected: Boolean, modifier: Modifier, onSelect: () -> Unit) {
    Surface(
        onSelect, modifier.heightIn(min = 48.dp).semantics { selected = isSelected }, shape = cardShape,
        color = if (isSelected) uappColors.accent.copy(alpha = 0.14f) else uappColors.card, contentColor = uappColors.text,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) uappColors.accent else uappColors.separator),
    ) {
        Row(Modifier.padding(12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Icon(category.icon, null, Modifier.size(20.dp), uappColors.accent)
            Text(category.title)
        }
    }
}
