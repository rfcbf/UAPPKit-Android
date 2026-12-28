package br.com.renatoferraz.uappkit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

internal enum class UAPPScreen { FEEDBACK, ROADMAP, CHANGELOG, ABOUT, DEVELOPER }

/** Uma tela só, por cima do app, com as telas do kit dentro. */
internal class UAPPKitActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val screen = intent.getStringExtra(SCREEN)?.let { name -> UAPPScreen.entries.firstOrNull { it.name == name } }
        val client = UAPPKit.session?.client
        if (screen == null || client == null) return finish()
        setContent { UAPPNavigation(client, screen, ::finish) }
    }

    companion object {
        const val SCREEN = "uapp.tela"
    }
}

@Composable
internal inline fun <reified T : ViewModel> uappModel(key: String? = null, crossinline make: () -> T): T =
    viewModel(key = key, factory = viewModelFactory { initializer { make() } })

/** A tela pedida e, por cima dela, no máximo uma outra ([overlay]): um item, a sugestão nova ou uma versão. */
@Composable
internal fun UAPPNavigation(client: UAPPClient, screen: UAPPScreen, onClose: () -> Unit) {
    var showsChangelog by rememberSaveable { mutableStateOf(false) }
    var overlay by rememberSaveable { mutableStateOf<String?>(null) }
    val back = {
        when {
            overlay != null -> overlay = null
            showsChangelog -> showsChangelog = false
            else -> onClose()
        }
    }
    BackHandler(overlay != null || showsChangelog, back)
    when {
        screen == UAPPScreen.CHANGELOG || showsChangelog -> {
            val model = uappModel { UAPPChangelogModel(client) }
            UAPPStart(model)
            UAPPThemed(UAPPKit.theme, model.projectColor) {
                val entry = model.entries.firstOrNull { it.slug == overlay }
                if (entry != null) UAPPChangelogEntryPage(entry, back) else UAPPChangelogPage(model, !showsChangelog, back) { overlay = it }
            }
        }
        screen == UAPPScreen.ABOUT || screen == UAPPScreen.DEVELOPER -> {
            val model = uappModel { UAPPAboutModel(client) }
            UAPPStart(model)
            UAPPThemed(UAPPKit.theme, model.projectColor) {
                if (screen == UAPPScreen.ABOUT) {
                    UAPPAboutPage(model, UAPPKit.about, back) { showsChangelog = true }
                } else {
                    UAPPDeveloperPage(model, back)
                }
            }
        }
        else -> {
            val model = uappModel { UAPPFeedbackModel(client, screen == UAPPScreen.ROADMAP) }
            UAPPStart(model)
            UAPPThemed(UAPPKit.theme, model.projectColor) { UAPPFeedbackArea(client, model, overlay, back) { overlay = it } }
        }
    }
}

/** Carrega ao abrir e atualiza, sem aviso, toda vez que a pessoa volta para a tela. */
@Composable
internal fun UAPPStart(model: UAPPScreenModel) = LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { model.refresh(isSilent = true) }

private const val NEW = "nova"

@Composable
private fun UAPPFeedbackArea(
    client: UAPPClient, model: UAPPFeedbackModel, overlay: String?, back: () -> Unit, onOpen: (String) -> Unit,
) {
    val item = overlay?.let(model::item)
    when {
        overlay == NEW -> {
            val compose = uappModel("nova-${model.submissions}") { UAPPComposeModel(client) }
            UAPPComposePage(compose, back) {
                model.submitted()
                back()
            }
        }
        item != null -> {
            val detail = uappModel("item-${item.id}") { UAPPDetailModel(client, item, model::replace) }
            UAPPStart(detail)
            UAPPDetailPage(detail, back)
        }
        else -> UAPPFeedbackPage(model, back, onOpen) { onOpen(NEW) }
    }
}
