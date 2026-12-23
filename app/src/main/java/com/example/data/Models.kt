package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class VideoCategory(val code: String, val labelVi: String) {
    DIY("DIY", "Tự làm"),
    AM_THUC("AM_THUC", "Ẩm thực"),
    DU_LICH("DU_LICH", "Du lịch"),
    CONG_NGHE("CONG_NGHE", "Công nghệ"),
    AM_NHAC("AM_NHAC", "Âm nhạc"),
    HOC_TAP("HOC_TAP", "Học tập"),
    DOI_SONG("DOI_SONG", "Đời sống");

    companion object {
        fun fromCode(raw: String?): VideoCategory =
            entries.firstOrNull { it.code == raw } ?: DIY
    }
}

enum class VideoVisibility(val code: String, val labelVi: String, val descriptionVi: String) {
    PUBLIC("PUBLIC", "Công khai", "Mọi người đều có thể xem và tương tác"),
    UNLISTED("UNLISTED", "Không công khai", "Chỉ người có liên kết mới xem được"),
    PRIVATE("PRIVATE", "Riêng tư", "Chỉ mình bạn mới nhìn thấy");

    companion object {
        fun fromCode(raw: String?): VideoVisibility =
            entries.firstOrNull { it.code == raw } ?: PUBLIC
    }
}

enum class ThumbnailPreset(val key: String, val labelVi: String) {
    SAIGON_COFFEE("saigon_coffee", "Cà phê Sài Gòn"),
    WOODCRAFT("woodcraft", "Đồ gỗ tự làm"),
    DALAT_VLOG("dalat_vlog", "Săn mây Đà Lạt"),
    STUDIO("studio", "Studio sáng tạo");

    companion object {
        fun fromKey(raw: String?): ThumbnailPreset =
            entries.firstOrNull { it.key == raw } ?: STUDIO
    }
}

@Keep
@IgnoreExtraProperties
data class Channel(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val bio: String? = null,
    val avatarUrl: String? = null,
    val bannerPreset: String? = "studio",
    val discoverable: Boolean = true,
    val videosCount: Long = 0L,
    val followersCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Video(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val channelName: String = "",
    val channelHandle: String = "",
    val channelAvatarUrl: String? = null,
    val title: String = "",
    val description: String? = null,
    val category: String = VideoCategory.DIY.code,
    val tags: List<String> = emptyList(),
    val visibility: String = VideoVisibility.PUBLIC.code,
    val durationSeconds: Long = 0L,
    val videoUri: String? = null,
    val thumbnailPreset: String = ThumbnailPreset.STUDIO.key,
    val thumbnailUri: String? = null,
    val viewsCount: Long = 0L,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val videoOwnerId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorAvatarUrl: String? = null,
    val content: String = "",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VideoLike(
    @DocumentId val id: String = "",
    val userId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FollowingChannel(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val channelHandle: String = "",
    val channelAvatarUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedVideo(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val title: String = "",
    val channelName: String = "",
    val thumbnailPreset: String = ThumbnailPreset.STUDIO.key,
    val thumbnailUri: String? = null,
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)
