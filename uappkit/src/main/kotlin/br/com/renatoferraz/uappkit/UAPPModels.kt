package br.com.renatoferraz.uappkit

import java.time.Instant
import java.time.OffsetDateTime
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json

/** Campo novo ou valor desconhecido do servidor nunca derruba a tela: o que o kit não conhece é ignorado. */
internal val UAPPJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
}

internal object UAPPInstantSerializer : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("UAPPInstant", PrimitiveKind.STRING)
    override fun deserialize(decoder: Decoder): Instant = OffsetDateTime.parse(decoder.decodeString()).toInstant()
    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(value.toString())
}

@Serializable
enum class UAPPFeedbackCategory {
    @SerialName("bug") BUG,
    @SerialName("feature") FEATURE,
    @SerialName("improvement") IMPROVEMENT,
    @SerialName("question") QUESTION;

    internal val key get() = name.lowercase()
}

@Serializable
enum class UAPPChangelogCategory {
    @SerialName("new") NEW,
    @SerialName("improved") IMPROVED,
    @SerialName("fixed") FIXED,
    @SerialName("security") SECURITY;

    internal val key get() = name.lowercase()
}

@Serializable
internal data class UAPPFeedbackTag(val id: String, val name: String, val color: String? = null)

@Serializable
internal data class UAPPFeedbackVoter(val displayName: String, val avatarUrl: String? = null)

@Serializable
internal data class UAPPStatus(
    val id: String,
    val key: String,
    val name: String,
    val position: Int,
    val color: String? = null,
    @SerialName("is_roadmap_visible") val isRoadmapVisible: Boolean? = null,
)

@Serializable
internal data class UAPPFeedbackItem(
    val id: String,
    val title: String,
    val body: String? = null,
    @SerialName("vote_count") val voteCount: Int = 0,
    @SerialName("public_comment_count") val commentCount: Int = 0,
    val category: UAPPFeedbackCategory? = null,
    val priority: Int = 0,
    @SerialName("viewer_voted") val viewerVoted: Boolean = false,
    @SerialName("created_at") @Serializable(UAPPInstantSerializer::class) val createdAt: Instant? = null,
    @SerialName("author_name") val authorName: String? = null,
    @SerialName("author_avatar_url") val authorAvatarUrl: String? = null,
    @SerialName("status_id") val statusId: String? = null,
    val voters: List<UAPPFeedbackVoter> = emptyList(),
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("image_urls") val imageUrls: List<String>? = null,
    val tags: List<UAPPFeedbackTag> = emptyList(),
) {
    val attachments get() = imageUrls ?: listOfNotNull(imageUrl)

    fun voting(enabled: Boolean): UAPPFeedbackItem {
        val change = if (enabled == viewerVoted) 0 else if (enabled) 1 else -1
        return copy(voteCount = maxOf(0, voteCount + change), viewerVoted = enabled)
    }
}

@Serializable
internal data class UAPPComment(
    val id: String,
    val body: String,
    val parentCommentId: String? = null,
    val likeCount: Int = 0,
    @Serializable(UAPPInstantSerializer::class) val createdAt: Instant,
    val authorKind: String = "community",
    val viewerLiked: Boolean = false,
    val authorName: String? = null,
    val authorAvatarUrl: String? = null,
    val imageUrl: String? = null,
    val imageUrls: List<String>? = null,
    val moderationState: String? = null,
) {
    val attachments get() = imageUrls ?: listOfNotNull(imageUrl)
    val isPending get() = moderationState == "pending"
}

@Serializable
internal data class UAPPChangelogSection(
    val category: UAPPChangelogCategory = UAPPChangelogCategory.IMPROVED,
    @SerialName("body_md") val body: String,
    val position: Int? = null,
    @SerialName("image_url") private val rawImageUrl: String? = null,
) {
    val imageUrl get() = rawImageUrl?.takeIf { it.startsWith("https://") }
}

@Serializable
internal data class UAPPChangelogEntry(
    val title: String,
    val slug: String,
    @SerialName("body_md") val body: String = "",
    @SerialName("description_md") val description: String? = null,
    val version: String? = null,
    val build: String? = null,
    val platform: String? = null,
    val sections: List<UAPPChangelogSection> = emptyList(),
    @SerialName("released_at") val releasedAt: String? = null,
    @SerialName("published_at") @Serializable(UAPPInstantSerializer::class) val publishedAt: Instant? = null,
) {
    /** Novidade só de aparelho Apple não aparece aqui. */
    val isForAndroid get() = platform == null || platform == "all" || platform == "android"
}

@Serializable
internal data class UAPPProject(
    val slug: String,
    val displayName: String? = null,
    val iconUrl: String? = null,
    val publicBaseURL: String? = null,
    val primaryColor: String? = null,
    val autoPublishSeconds: Int? = null,
)

@Serializable
internal data class UAPPAboutApp(
    val name: String,
    val subtitle: String? = null,
    /** Só o app que também está no Google Play aparece aqui; quem só está na App Store não abriria no Android. */
    val playStoreURL: String? = null,
    val iconURL: String? = null,
)

@Serializable
internal data class UAPPAbout(
    @SerialName("developer_name") val developerName: String? = null,
    @SerialName("developer_image_url") val imageUrl: String? = null,
    @SerialName("developer_bio") val bio: String? = null,
    @SerialName("developer_bio_default_language") val bioLanguage: String = "pt-BR",
    @SerialName("developer_bio_translations") val bioTranslations: Map<String, String> = emptyMap(),
    @SerialName("about_apps") val apps: List<UAPPAboutApp> = emptyList(),
    @SerialName("social_links") val socialLinks: Map<String, String> = emptyMap(),
    @SerialName("support_email") val supportEmail: String? = null,
    @SerialName("app_description") val appDescription: String? = null,
) {
    fun bio(language: String): String? =
        (if (language == bioLanguage) null else bioTranslations[language])?.ifBlank { null } ?: bio?.ifBlank { null }
}

internal interface UAPPProjectResponse {
    val project: UAPPProject?
}

@Serializable
internal data class UAPPFeedbackResponse(
    override val project: UAPPProject? = null,
    val items: List<UAPPFeedbackItem> = emptyList(),
    val statuses: List<UAPPStatus> = emptyList(),
    val nextCursor: String? = null,
) : UAPPProjectResponse

@Serializable
internal data class UAPPChangelogResponse(
    override val project: UAPPProject? = null,
    val entries: List<UAPPChangelogEntry> = emptyList(),
    val nextCursor: String? = null,
) : UAPPProjectResponse

@Serializable
internal data class UAPPCommentsResponse(
    override val project: UAPPProject? = null,
    val comments: List<UAPPComment> = emptyList(),
    val nextCursor: String? = null,
) : UAPPProjectResponse

@Serializable
internal data class UAPPAboutResponse(
    override val project: UAPPProject? = null,
    val about: UAPPAbout,
) : UAPPProjectResponse

@Serializable
internal data class UAPPErrorResponse(val error: String? = null, override val project: UAPPProject? = null) : UAPPProjectResponse

@Serializable
internal data class UAPPSubmitResponse(val id: String? = null)

internal data class UAPPRoadmapColumn(val status: UAPPStatus, val items: List<UAPPFeedbackItem>)
