package br.com.renatoferraz.uappkit

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil3.compose.AsyncImage

/** Sobre o app. Abre na hora, com o que já está no aparelho; a descrição e o suporte chegam do servidor. */
@Composable
internal fun UAPPAboutPage(
    model: UAPPAboutModel, configuration: UAPPAboutConfiguration, onBack: () -> Unit, onOpenChangelog: () -> Unit,
) {
    val context = LocalContext.current
    val app = remember { UAPPKit.appInfo(context) }
    var picksTopic by rememberSaveable { mutableStateOf(false) }
    UAPPPage(uappText("screen.about"), onBack, isRoot = true, notice = model.notice, onNoticeShown = { model.notice = null }) {
        UAPPAboutColumn {
            Column(Modifier.uappReadable(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                val icon = remember { context.applicationInfo.loadIcon(context.packageManager).toBitmap(256, 256).asImageBitmap() }
                Image(icon, null, Modifier.size(88.dp).clip(RoundedCornerShape(20.dp)))
                Text(app.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                val description = model.about?.appDescription?.ifBlank { null } ?: configuration.shortDescription
                if (description != null) {
                    Text(remember(description) { uappMarkdown(description) }, color = uappColors.secondaryText, textAlign = TextAlign.Center)
                }
                UAPPBadge(app.versionText?.let { uappText("about.version", it) } ?: uappText("about.version_unavailable"), uappColors.accent)
                UAPPBadge(uappText("about.kit_version", UAPPKit.VERSION), uappColors.secondaryText)
            }
            val email = UAPPSupportMail.address(model.about?.supportEmail)
            val links = listOfNotNull(
                safeUrl(configuration.websiteUrl)?.let { Triple("about.website", UAPPIcons.Globe, it) },
                safeUrl(configuration.privacyPolicyUrl)?.let { Triple("about.privacy", UAPPIcons.Lock, it) },
                safeUrl(configuration.termsOfUseUrl)?.let { Triple("about.terms", UAPPIcons.Document, it) },
            )
            if (configuration.showsChangelog || configuration.showsStoreReview || email != null || links.isNotEmpty()) {
                UAPPSectionTitle(uappText("about.resources"))
            }
            if (configuration.showsChangelog) UAPPLinkRow(UAPPIcons.Clock, uappText("screen.changelog"), isExternal = false, onOpenChangelog)
            if (configuration.showsStoreReview) UAPPLinkRow(UAPPIcons.Star, uappText("about.rate_app")) { context.openStore() }
            if (email != null) UAPPLinkRow(UAPPIcons.Question, uappText("about.support")) { picksTopic = true }
            links.forEach { (title, icon, url) -> UAPPLinkRow(icon, uappText(title)) { context.openUrl(url) } }
            if (picksTopic && email != null) {
                UAPPTopicDialog({ picksTopic = false }) { topic ->
                    picksTopic = false
                    val system = "Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT})"
                    val mail = UAPPSupportMail.make(email, app, topic, system, "${Build.MANUFACTURER} ${Build.MODEL}")
                    if (!context.write(mail)) model.notice = uappText("support.mail.unavailable", email)
                }
            }
        }
    }
}

/** A página do app no Google Play; sem a loja no aparelho, a do site. */
internal fun Context.openStore() {
    if (!openUrl("market://details?id=$packageName")) openUrl("https://play.google.com/store/apps/details?id=$packageName")
}

private fun Context.write(mail: UAPPSupportMail) = open(
    Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(mail.address))
        .putExtra(Intent.EXTRA_SUBJECT, mail.subject)
        .putExtra(Intent.EXTRA_TEXT, mail.body),
)

@Composable
private fun UAPPTopicDialog(onClose: () -> Unit, onPick: (UAPPSupportTopic) -> Unit) {
    AlertDialog(
        onClose,
        confirmButton = { TextButton(onClose) { Text(uappText("common.cancel")) } },
        title = { Text(uappText("support.topic.prompt")) },
        text = {
            Column {
                UAPPSupportTopic.entries.forEach { topic ->
                    val icon = when (topic) {
                        UAPPSupportTopic.QUESTION -> UAPPIcons.Question
                        UAPPSupportTopic.PROBLEM -> UAPPIcons.Warning
                        UAPPSupportTopic.SUGGESTION -> UAPPIcons.Idea
                    }
                    TextButton({ onPick(topic) }) {
                        Icon(icon, null, Modifier.padding(end = 12.dp))
                        Text(topic.title, Modifier.weight(1f))
                    }
                }
            }
        },
        containerColor = uappColors.card,
    )
}

private val socialNames = mapOf(
    "youtube" to "YouTube", "x" to "X", "instagram" to "Instagram", "tiktok" to "TikTok", "linkedin" to "LinkedIn", "facebook" to "Facebook",
)

/** Sobre o desenvolvedor: quem é, os outros apps e as redes. */
@Composable
internal fun UAPPDeveloperPage(model: UAPPAboutModel, onBack: () -> Unit) {
    val context = LocalContext.current
    UAPPPage(
        uappText("screen.developer_about"), onBack, isRoot = true, notice = model.notice, onNoticeShown = { model.notice = null },
    ) {
        UAPPLoaded(model) {
            val about = model.about ?: return@UAPPLoaded
            UAPPAboutColumn {
                safeUrl(about.imageUrl)?.let {
                    Column(Modifier.uappReadable(), horizontalAlignment = Alignment.CenterHorizontally) {
                        AsyncImage(it, null, Modifier.size(112.dp).clip(RoundedCornerShape(56.dp)), contentScale = ContentScale.Crop)
                    }
                }
                about.developerName?.ifBlank { null }?.let { UAPPSectionTitle(it) }
                about.bio(UAPPTexts.language)?.let { Text(remember(it) { uappMarkdown(it) }) }
                val apps = about.apps.filter { safeUrl(it.playStoreURL) != null }
                if (apps.isNotEmpty()) UAPPSectionTitle(uappText("about.apps"))
                apps.forEach { app -> UAPPAppCard(app) { context.openUrl(app.playStoreURL.orEmpty()) } }
                model.publicUrl?.let { url ->
                    UAPPCard(onClick = { context.openUrl(url) }) {
                        Text(uappText("about.discovery.title"), fontWeight = FontWeight.SemiBold)
                        Text(uappText("about.discovery.message"), color = uappColors.secondaryText)
                    }
                }
                val links = about.socialLinks.toSortedMap().filterValues { safeUrl(it) != null }
                if (links.isNotEmpty()) UAPPSectionTitle(uappText("about.social"))
                links.forEach { (name, url) -> UAPPLinkRow(UAPPIcons.Globe, socialNames[name] ?: name) { context.openUrl(url) } }
            }
        }
    }
}

@Composable
private fun UAPPAppCard(app: UAPPAboutApp, onOpen: () -> Unit) {
    UAPPCard(onClick = onOpen) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            safeUrl(app.iconURL)?.let { AsyncImage(it, null, Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))) }
            Column {
                Text(app.name, fontWeight = FontWeight.SemiBold)
                app.subtitle?.ifBlank { null }?.let { Text(it, color = uappColors.secondaryText) }
            }
        }
    }
}

@Composable
private fun UAPPAboutColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.uappReadable(560.dp), Arrangement.spacedBy(14.dp), content = content)
    }
}
