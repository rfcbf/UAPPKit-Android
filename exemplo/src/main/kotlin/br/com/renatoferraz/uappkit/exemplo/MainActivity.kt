package br.com.renatoferraz.uappkit.exemplo

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.renatoferraz.uappkit.UAPPAboutConfiguration
import br.com.renatoferraz.uappkit.UAPPFunnelEvent
import br.com.renatoferraz.uappkit.UAPPKit

class ExampleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        UAPPKit.setup(this, BuildConfig.UAPP_SLUG, BuildConfig.UAPP_HOST)
    }
}

/** Um botão para cada coisa que os apps usam. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme { Surface { Buttons() } } }
    }

    override fun onStart() {
        super.onStart()
        UAPPKit.track(UAPPFunnelEvent.AppOpened)
    }

    @Composable
    private fun Buttons() {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(12.dp),
        ) {
            Text("UAPPKit ${UAPPKit.VERSION}", style = MaterialTheme.typography.headlineSmall)
            Action("Sugestões") { UAPPKit.showFeedback(this@MainActivity) }
            Action("Roadmap") { UAPPKit.showRoadmap(this@MainActivity) }
            Action("Novidades") { UAPPKit.showChangelog(this@MainActivity) }
            Action("Sobre o app") {
                UAPPKit.showAbout(
                    this@MainActivity,
                    UAPPAboutConfiguration("App de exemplo do UAPPKit.", showsChangelog = true, showsStoreReview = true),
                )
            }
            Action("Sobre o desenvolvedor") { UAPPKit.showDeveloperAbout(this@MainActivity) }
            Action("Entrar como Pessoa de Teste") { UAPPKit.identify("teste", "Pessoa de Teste", mapOf("papel" to "teste")) }
            Action("Sair") { UAPPKit.reset() }
            Action("Funil: tela de planos") { UAPPKit.track(UAPPFunnelEvent.PaywallViewed("exemplo")) }
        }
    }

    @Composable
    private fun Action(title: String, onClick: () -> Unit) = Button(onClick, Modifier.fillMaxWidth()) { Text(title) }
}
