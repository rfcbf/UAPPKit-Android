package br.com.renatoferraz.uappkit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class UAPPLoad {
    LOADING, READY, OFFLINE, HIDDEN;

    companion object {
        /** `403` quer dizer que o dono do app escondeu a tela: não adianta tentar de novo. */
        fun of(error: UAPPKitException) = if (error is UAPPKitException.Http && error.status == 403) HIDDEN else OFFLINE
    }
}

/** O que toda tela do kit tem: o carregamento, a cor do projeto e o aviso embaixo. */
internal abstract class UAPPScreenModel(protected val client: UAPPClient) : ViewModel() {
    var load by mutableStateOf(UAPPLoad.LOADING)
        protected set
    var isRefreshing by mutableStateOf(false)
        private set
    var projectColor by mutableStateOf(hexColor(client.project?.primaryColor))
        private set
    var notice by mutableStateOf<String?>(null)

    protected abstract suspend fun fetch()

    /** Com a lista já na tela, uma falha não apaga nada: só avisa, se a pessoa pediu para atualizar. */
    fun refresh(isSilent: Boolean = false) {
        if (isRefreshing) return
        isRefreshing = true
        viewModelScope.launch {
            try {
                fetch()
                load = UAPPLoad.READY
            } catch (error: UAPPKitException) {
                val failure = UAPPLoad.of(error)
                if (load != UAPPLoad.READY || failure == UAPPLoad.HIDDEN) {
                    load = failure
                } else if (!isSilent) {
                    notice = uappText("unavailable.load_error")
                }
            } finally {
                projectColor = hexColor(client.project?.primaryColor)
                isRefreshing = false
            }
        }
    }

    fun retry() {
        load = UAPPLoad.LOADING
        refresh()
    }

    /** O app de demonstração publica sozinho em alguns segundos: avisa e atualiza quando a hora chega. */
    protected suspend fun afterSubmit(demoText: String, sentText: String?) {
        val seconds = client.project?.autoPublishSeconds?.takeIf { it > 0 }
        notice = if (seconds == null) sentText else uappText(demoText, seconds)
        refresh(isSilent = true)
        if (seconds != null) {
            delay(seconds * 1000L)
            refresh(isSilent = true)
        }
    }
}

/** Sugestões e roadmap: a mesma lista, arrumada de dois jeitos. */
internal class UAPPFeedbackModel(client: UAPPClient, val isRoadmap: Boolean) : UAPPScreenModel(client) {
    var items by mutableStateOf<List<UAPPFeedbackItem>>(emptyList())
        private set
    var statuses by mutableStateOf<List<UAPPStatus>>(emptyList())
        private set
    var filter by mutableStateOf(UAPPFeedbackFilter())

    /** Quantas sugestões já saíram: cada uma nova começa em branco. */
    var submissions by mutableIntStateOf(0)
        private set
    var votingIds by mutableStateOf<Set<String>>(emptySet())
        private set

    val visible get() = filter.apply(items)
    val columns get() = statuses.filter { filter.statusId == null || it.id == filter.statusId }
        .map { status -> UAPPRoadmapColumn(status, visible.filter { it.statusId == status.id }) }

    override suspend fun fetch() {
        if (isRoadmap) {
            val columns = client.roadmap()
            statuses = columns.map { it.status }
            items = columns.flatMap { it.items }
        } else {
            val page = client.feedback()
            statuses = page.statuses
            items = page.items
        }
    }

    fun item(id: String) = items.firstOrNull { it.id == id }

    fun replace(item: UAPPFeedbackItem) {
        items = items.map { if (it.id == item.id) item else it }
    }

    /** O voto aparece na hora e volta atrás se o servidor recusar. */
    fun vote(id: String) {
        val original = item(id) ?: return
        if (id in votingIds) return
        votingIds = votingIds + id
        replace(original.voting(!original.viewerVoted))
        viewModelScope.launch {
            try {
                client.vote(id, !original.viewerVoted)
            } catch (_: UAPPKitException) {
                replace(original)
                notice = uappText("detail.reaction_error")
            } finally {
                votingIds = votingIds - id
            }
        }
    }

    fun submitted() {
        submissions += 1
        viewModelScope.launch { afterSubmit("feedback.demo_auto_publish", uappText("feedback.demo_title")) }
    }
}

internal class UAPPDetailModel(
    client: UAPPClient,
    first: UAPPFeedbackItem,
    private val onUpdate: (UAPPFeedbackItem) -> Unit,
) : UAPPScreenModel(client) {
    var item by mutableStateOf(first)
        private set
    var status by mutableStateOf<UAPPStatus?>(null)
        private set
    var comments by mutableStateOf<List<UAPPComment>>(emptyList())
        private set
    var draft by mutableStateOf("")
    var images by mutableStateOf<List<ByteArray>>(emptyList())
    var replyingTo by mutableStateOf<UAPPComment?>(null)
    var isSending by mutableStateOf(false)
        private set
    private var isVoting = false

    val canSend get() = !isSending && draft.isNotBlank()

    override suspend fun fetch() {
        val page = client.feedback(item.id)
        val updated = page.items.firstOrNull { it.id == item.id } ?: throw UAPPKitException.Http(403, null)
        item = updated
        status = page.statuses.firstOrNull { it.id == updated.statusId }
        onUpdate(updated)
        comments = client.comments(item.id)
    }

    fun vote() = change { client.vote(item.id, !item.viewerVoted) }

    fun vote(comment: UAPPComment) = change { client.vote(item.id, !comment.viewerLiked, comment.id) }

    private fun change(action: suspend () -> Unit) {
        if (isVoting) return
        isVoting = true
        viewModelScope.launch {
            try {
                action()
                refresh(isSilent = true)
            } catch (_: UAPPKitException) {
                notice = uappText("detail.reaction_error")
            } finally {
                isVoting = false
            }
        }
    }

    fun discard() {
        draft = ""
        images = emptyList()
        replyingTo = null
    }

    fun send() {
        if (!canSend) return
        isSending = true
        viewModelScope.launch {
            try {
                client.submitComment(item.id, draft.trim(), replyingTo?.id, images)
                discard()
                isSending = false
                afterSubmit("detail.comment_demo_auto_publish", uappText("detail.comment_submitted"))
            } catch (_: UAPPKitException) {
                notice = uappText("detail.comment_error")
            } finally {
                isSending = false
            }
        }
    }
}

internal class UAPPComposeModel(private val client: UAPPClient) : ViewModel() {
    var title by mutableStateOf("")
    var details by mutableStateOf("")
    var category by mutableStateOf(UAPPFeedbackCategory.FEATURE)
    var images by mutableStateOf<List<ByteArray>>(emptyList())
    var isSending by mutableStateOf(false)
        private set
    var hasFailed by mutableStateOf(false)
        private set

    val isTitleShort get() = title.trim().length < MINIMUM_TITLE
    val canSend get() = !isSending && !isTitleShort

    fun send(onSent: () -> Unit) {
        if (!canSend) return
        isSending = true
        hasFailed = false
        viewModelScope.launch {
            try {
                client.submitFeedback(title.trim(), details.trim(), category, images)
                onSent()
            } catch (_: UAPPKitException) {
                hasFailed = true
            } finally {
                isSending = false
            }
        }
    }

    private companion object {
        const val MINIMUM_TITLE = 3
    }
}

internal class UAPPChangelogModel(client: UAPPClient) : UAPPScreenModel(client) {
    var entries by mutableStateOf<List<UAPPChangelogEntry>>(emptyList())
        private set
    var nextCursor by mutableStateOf<String?>(null)
        private set
    var isLoadingMore by mutableStateOf(false)
        private set
    var query by mutableStateOf("")
    private val seenCursors = mutableSetOf<String>()

    val visible get() = newestFirst(entries).filter { it.matches(query) }

    override suspend fun fetch() {
        val page = client.changelog()
        entries = page.entries.distinctBy { it.slug }
        seenCursors.clear()
        nextCursor = page.nextCursor
    }

    fun loadMore() {
        val cursor = nextCursor ?: return
        if (isLoadingMore || isRefreshing) return
        isLoadingMore = true
        viewModelScope.launch {
            try {
                val page = client.changelog(cursor)
                entries = (entries + page.entries).distinctBy { it.slug }
                seenCursors += cursor
                nextCursor = page.nextCursor?.takeUnless { it in seenCursors }
            } catch (_: UAPPKitException) {
                notice = uappText("changelog.load_error")
            } finally {
                isLoadingMore = false
            }
        }
    }
}

/** Sobre o app e sobre o desenvolvedor: os dois leem a mesma resposta. */
internal class UAPPAboutModel(client: UAPPClient) : UAPPScreenModel(client) {
    var about by mutableStateOf<UAPPAbout?>(null)
        private set
    val publicUrl get() = safeUrl(client.project?.publicBaseURL)

    override suspend fun fetch() {
        about = client.about()
    }
}
