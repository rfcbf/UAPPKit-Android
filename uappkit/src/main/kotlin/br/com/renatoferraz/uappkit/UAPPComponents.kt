package br.com.renatoferraz.uappkit

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

internal val cardShape = RoundedCornerShape(16.dp)

/** `false` quando nenhum app do aparelho abre o endereço. */
internal fun Context.open(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
}

internal fun Context.openUrl(url: String) = open(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

/** A moldura das telas do kit: título, voltar ou fechar, botões e o aviso embaixo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UAPPPage(
    title: String,
    onBack: () -> Unit,
    isRoot: Boolean,
    notice: String? = null,
    onNoticeShown: () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    floating: @Composable () -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(notice) {
        if (notice == null) return@LaunchedEffect
        snackbar.showSnackbar(notice)
        onNoticeShown()
    }
    Scaffold(
        containerColor = uappColors.background,
        contentColor = uappColors.text,
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    val icon = if (isRoot) UAPPIcons.Close else UAPPIcons.Back
                    UAPPIconButton(icon, uappText(if (isRoot) "navigation.close" else "changelog.back"), onClick = onBack)
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = uappColors.background, scrolledContainerColor = uappColors.background,
                    titleContentColor = uappColors.text,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = floating,
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), content = content)
    }
}

@Composable
internal fun UAPPIconButton(
    icon: ImageVector, label: String, isEnabled: Boolean = true, tint: Color = uappColors.accent, onClick: () -> Unit,
) {
    IconButton(onClick, enabled = isEnabled) {
        Icon(icon, label, tint = if (isEnabled) tint else uappColors.secondaryText.copy(alpha = 0.4f))
    }
}

/** Carregando, sem internet, escondida pelo dono do app, ou o conteúdo (que se atualiza puxando para baixo). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UAPPLoaded(model: UAPPScreenModel, content: @Composable () -> Unit) {
    when (model.load) {
        UAPPLoad.LOADING -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        UAPPLoad.HIDDEN -> UAPPMessage(R.drawable.uapp_mascot_connection_error, uappText("unavailable.title"), uappText("unavailable.content"))
        UAPPLoad.OFFLINE -> UAPPMessage(
            R.drawable.uapp_mascot_connection_error, uappText("unavailable.title"), uappText("unavailable.load_error"), model::retry,
        )
        UAPPLoad.READY -> PullToRefreshBox(model.isRefreshing, { model.refresh() }, Modifier.fillMaxSize()) { content() }
    }
}

@Composable
internal fun UAPPMessage(mascot: Int, title: String, message: String? = null, onRetry: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(mascot), null, Modifier.heightIn(max = 180.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        if (message != null) Text(message, color = uappColors.secondaryText, textAlign = TextAlign.Center)
        if (onRetry != null) Button(onRetry) { Text(uappText("common.retry")) }
    }
}

@Composable
internal fun UAPPSectionTitle(text: String, detail: String? = null) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(
            text, Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
        )
        if (detail != null) Text(detail, color = uappColors.secondaryText, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun UAPPCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth(), cardShape, uappColors.card, uappColors.text,
        border = BorderStroke(1.dp, uappColors.separator.copy(alpha = 0.5f)),
    ) {
        Column((if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)).padding(16.dp), content = content)
    }
}

/** Linha com ícone que abre alguma coisa (Sobre, redes sociais). */
@Composable
internal fun UAPPLinkRow(icon: ImageVector, title: String, isExternal: Boolean = true, onClick: () -> Unit) {
    Surface(
        onClick, Modifier.fillMaxWidth(), shape = cardShape, color = uappColors.card, contentColor = uappColors.text,
        border = BorderStroke(1.dp, uappColors.separator.copy(alpha = 0.5f)),
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = uappColors.accent)
            Text(title, Modifier.weight(1f))
            if (isExternal) Icon(UAPPIcons.External, null, Modifier.size(16.dp), uappColors.secondaryText)
        }
    }
}

@Composable
internal fun UAPPBadge(text: String, color: Color, isFilled: Boolean = false, icon: ImageVector? = null, label: String = text) {
    // Numa cor de fundo clara, o texto da própria cor não se lê: mistura com a cor do texto da tela.
    val content = if (isFilled) textOn(color) else androidx.compose.ui.graphics.lerp(color, uappColors.text, 0.35f)
    Row(
        Modifier.clip(CircleShape).background(if (isFilled) color else color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 5.dp).clearAndSetSemantics { contentDescription = label },
        Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(14.dp), content)
        Text(text, color = content, maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun UAPPAvatar(name: String, url: String?, size: Dp = 40.dp) {
    val initials = name.split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1) }.uppercase()
    Box(
        Modifier.size(size).clip(CircleShape).background(uappColors.secondaryText.copy(alpha = 0.14f)).clearAndSetSemantics {},
        Alignment.Center,
    ) {
        Text(initials, color = uappColors.secondaryText, style = MaterialTheme.typography.labelMedium)
        safeUrl(url)?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

/** No tablet e no aparelho aberto, o texto não atravessa a tela inteira. */
internal fun Modifier.uappReadable(max: Dp = 720.dp) = widthIn(max = max).fillMaxWidth()

/**
 * Tela com campo de texto: com o teclado aberto, a barra em cima dele traz as setas para o campo anterior e o próximo e
 * o botão de fechar; tocar fora do campo também fecha.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UAPPKeyboardArea(content: @Composable BoxScope.() -> Unit) {
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxSize().imePadding().pointerInput(focus) { detectTapGestures { focus.clearFocus() } }) {
        Box(Modifier.weight(1f).fillMaxWidth(), content = content)
        if (WindowInsets.isImeVisible) {
            UAPPKeyboardBar(
                { focus.moveFocus(FocusDirection.Previous) }, { focus.moveFocus(FocusDirection.Next) }, { focus.clearFocus() },
            )
        }
    }
}

@Composable
internal fun UAPPKeyboardBar(onPrevious: () -> Unit, onNext: () -> Unit, onClose: () -> Unit) {
    Column(Modifier.background(uappColors.card)) {
        HorizontalDivider(color = uappColors.separator)
        Row(Modifier.fillMaxWidth()) {
            UAPPIconButton(UAPPIcons.ArrowUp, uappText("navigation.previous_field"), onClick = onPrevious)
            UAPPIconButton(UAPPIcons.ArrowDown, uappText("navigation.next_field"), onClick = onNext)
            Spacer(Modifier.weight(1f).width(1.dp))
            UAPPIconButton(UAPPIcons.Keyboard, uappText("navigation.close"), onClick = onClose)
        }
    }
}
