package br.com.renatoferraz.uappkit

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.core.content.edit
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** O que a tela Sobre mostra além do que vem do servidor. */
data class UAPPAboutConfiguration(
    val shortDescription: String? = null,
    val websiteUrl: String? = null,
    val privacyPolicyUrl: String? = null,
    val termsOfUseUrl: String? = null,
    val showsChangelog: Boolean = false,
    val showsStoreReview: Boolean = false,
)

/**
 * Novidades, sugestões, roadmap, sobre e o funil de assinatura do UAPP.
 *
 * Chamar [setup] no `onCreate` do `Application`, antes de qualquer outra coisa do kit.
 */
object UAPPKit {
    const val VERSION = "0.1.0"

    internal class Session(
        val client: UAPPClient,
        val tracker: UAPPFunnelTracker,
        val projectId: String,
    )

    @SuppressLint("StaticFieldLeak") // Sempre o contexto do aplicativo, que vive tanto quanto o kit.
    private lateinit var context: Context
    internal var session: Session? = null
        private set
    internal var theme = UAPPTheme()
        private set
    internal var about = UAPPAboutConfiguration()
        private set

    @Volatile
    private var identity: UAPPIdentity? = null

    /** Os testes trocam o servidor por um de mentira e o andamento por um controlado. */
    internal var makeTransport: () -> UAPPTransport = { UAPPHttpTransport() }
    internal var scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** [projectId] é o `public_slug` do app no UAPP; [locale], o idioma do app (sem ele, o do aparelho). */
    fun setup(context: Context, projectId: String, theme: UAPPTheme = UAPPTheme(), locale: Locale? = null) =
        setup(context, projectId, UAPPConfiguration.DEFAULT_HOST, theme, locale)

    /** Com outro servidor (vazio é o de sempre): só para o exemplo e os testes. */
    fun setup(context: Context, projectId: String, host: String, theme: UAPPTheme = UAPPTheme(), locale: Locale? = null) {
        this.context = context.applicationContext
        this.theme = theme
        setLocale(locale ?: context.resources.configuration.locales[0])
        val configuration = UAPPConfiguration(projectId, host.trimEnd('/').ifEmpty { UAPPConfiguration.DEFAULT_HOST })
        val storage = storage(this.context)
        val installation = installationId(storage, projectId)
        val version = appInfo(this.context).version
        val tracker = UAPPFunnelTracker(configuration, makeTransport(), storage, installation, version)
        session = Session(
            UAPPClient(configuration, makeTransport(), installation, { UAPPTexts.language }, { identity }), tracker, projectId,
        )
        // Manda o que ficou esperando de uma vez em que não havia internet.
        scope.launch { tracker.flush() }
    }

    /** Chamar quando o idioma do app muda. */
    fun setLocale(locale: Locale) {
        check(::context.isInitialized) { "Chame UAPPKit.setup primeiro." }
        UAPPTexts.install(context, locale)
    }

    /** A pessoa conectada: as sugestões e os comentários saem com o nome dela. */
    fun identify(userId: String, displayName: String? = null, traits: Map<String, String> = emptyMap()) {
        identity = UAPPIdentity(userId, displayName?.ifBlank { null }, traits)
    }

    /** Ao sair da conta. */
    fun reset() {
        identity = null
    }

    fun track(event: UAPPFunnelEvent) {
        val tracker = session?.tracker ?: return
        scope.launch { if (tracker.record(event)) tracker.flush() }
    }

    fun showFeedback(from: Context) = show(from, UAPPScreen.FEEDBACK)

    fun showRoadmap(from: Context) = show(from, UAPPScreen.ROADMAP)

    fun showChangelog(from: Context) = show(from, UAPPScreen.CHANGELOG)

    fun showDeveloperAbout(from: Context) = show(from, UAPPScreen.DEVELOPER)

    fun showAbout(from: Context, configuration: UAPPAboutConfiguration = UAPPAboutConfiguration()) {
        about = configuration
        show(from, UAPPScreen.ABOUT)
    }

    private fun show(from: Context, screen: UAPPScreen) {
        if (session == null) throw UAPPKitException.NotConfigured()
        val intent = Intent(from, UAPPKitActivity::class.java).putExtra(UAPPKitActivity.SCREEN, screen.name)
        if (from !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        from.startActivity(intent)
    }

    internal fun storage(context: Context): SharedPreferences = context.getSharedPreferences("uappkit", Context.MODE_PRIVATE)

    /** Um número sorteado para esta instalação, sem ligação com a pessoa nem com o aparelho. */
    internal fun installationId(storage: SharedPreferences, projectId: String): String {
        val key = "installation.$projectId"
        storage.getString(key, null)?.let { return it }
        return UUID.randomUUID().toString().also { storage.edit { putString(key, it) } }
    }

    internal fun appInfo(context: Context): UAPPAppInfo {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val name = context.applicationInfo.loadLabel(context.packageManager).toString()
        return UAPPAppInfo(name, info.versionName, info.longVersionCode.toString())
    }
}
