package com.example.data

import com.example.util.sanitizeHandle
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class VinaClipRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Vui lòng đăng nhập bằng Google trước khi thao tác.")

    // --- CHANNELS ---

    fun observeMyChannel(userId: String): Flow<Channel?> =
        db.collection("channels").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                rethrowPureCancellationOrLog(error, OperationType.GET, "channels/$userId", userId)
            }

    fun observeChannel(channelId: String, currentUserId: String): Flow<Channel?> =
        db.collection("channels").document(channelId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                rethrowPureCancellationOrLog(error, OperationType.GET, "channels/$channelId", currentUserId)
            }

    fun observeDiscoverableChannels(currentUserId: String): Flow<List<Channel>> =
        db.collection("channels")
            .whereEqualTo("discoverable", true)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.followersCount }
            }
            .catch { error ->
                rethrowPureCancellationOrLog(error, OperationType.LIST, "channels", currentUserId)
            }

    suspend fun ensureMyChannel(
        defaultDisplayName: String,
        avatarUrl: String?,
    ): Result<Unit> {
        var path = "channels"
        return try {
            val uid = requireUserId()
            val ref = db.collection("channels").document(uid)
            path = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val safeName = defaultDisplayName.trim().ifBlank { "Nhà sáng tạo Việt" }.take(60)
                    .let { if (it.length < 2) "Kênh Việt" else it }
                val handle = sanitizeHandle(safeName, uid)
                val payload = buildMap<String, Any> {
                    put("ownerId", uid)
                    put("displayName", safeName)
                    put("handle", handle)
                    put("bio", "Kênh video tự làm trên VinaClip — chia sẻ sáng tạo mỗi ngày.")
                    if (!avatarUrl.isNullOrBlank()) put("avatarUrl", avatarUrl.take(500))
                    put("bannerPreset", ThumbnailPreset.STUDIO.key)
                    put("discoverable", true)
                    put("videosCount", 0L)
                    put("followersCount", 0L)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChannelProfile(
        displayName: String,
        handle: String,
        bio: String,
        bannerPreset: String,
    ): Result<Unit> {
        var path = "channels"
        return try {
            val uid = requireUserId()
            val trimmedName = displayName.trim()
            val cleanedHandle = sanitizeHandle(handle.trim().removePrefix("@"), uid)
            val trimmedBio = bio.trim().take(300)
            require(trimmedName.length in 2..60) { "Tên kênh phải từ 2 đến 60 ký tự." }
            require(cleanedHandle.length in 3..32) { "Handle phải từ 3 đến 32 ký tự." }

            val ref = db.collection("channels").document(uid)
            path = ref.path
            val updates = mapOf(
                "displayName" to trimmedName,
                "handle" to cleanedHandle,
                "bio" to trimmedBio,
                "bannerPreset" to bannerPreset.take(64),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- VIDEOS ---

    fun observePublicVideos(currentUserId: String): Flow<List<Video>> =
        db.collection("videos")
            .whereEqualTo("visibility", VideoVisibility.PUBLIC.code)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Video::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                rethrowPureCancellationOrLog(error, OperationType.LIST, "videos", currentUserId)
            }

    fun observeMyVideos(userId: String): Flow<List<Video>> =
        db.collection("videos")
            .whereEqualTo("ownerId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Video::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                rethrowPureCancellationOrLog(error, OperationType.LIST, "videos", userId)
            }

    fun observeVideo(videoId: String, currentUserId: String): Flow<Video?> =
        db.collection("videos").document(videoId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(Video::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                rethrowPureCancellationOrLog(error, OperationType.GET, "videos/$videoId", currentUserId)
            }

    suspend fun uploadVideo(
        channel: Channel,
        title: String,
        description: String,
        category: VideoCategory,
        tagsRaw: String,
        visibility: VideoVisibility,
        durationSeconds: Long,
        videoUri: String?,
        thumbnailPreset: ThumbnailPreset,
        thumbnailUri: String?,
    ): Result<String> {
        var path = "videos"
        return try {
            val uid = requireUserId()
            val trimmedTitle = title.trim()
            require(trimmedTitle.length in 3..120) { "Tiêu đề video phải từ 3 đến 120 ký tự." }
            val trimmedDesc = description.trim().take(2000)
            val tags = tagsRaw.split(",", "#", " ")
                .map { it.trim().lowercase().take(32) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(8)

            val safeDuration = durationSeconds.coerceIn(0L, 36000L)
            val videoRef = db.collection("videos").document()
            path = videoRef.path
            val payload = buildMap<String, Any> {
                put("ownerId", uid)
                put("channelName", channel.displayName.ifBlank { "Kênh Việt" }.take(60))
                put("channelHandle", channel.handle.ifBlank { sanitizeHandle("kenhviet", uid) }.take(32))
                if (!channel.avatarUrl.isNullOrBlank()) put("channelAvatarUrl", channel.avatarUrl.take(500))
                put("title", trimmedTitle)
                if (trimmedDesc.isNotEmpty()) put("description", trimmedDesc)
                put("category", category.code)
                put("tags", tags)
                put("visibility", visibility.code)
                put("durationSeconds", safeDuration)
                if (!videoUri.isNullOrBlank()) put("videoUri", videoUri.trim().take(1000))
                put("thumbnailPreset", thumbnailPreset.key)
                if (!thumbnailUri.isNullOrBlank()) put("thumbnailUri", thumbnailUri.trim().take(1000))
                put("viewsCount", 0L)
                put("likesCount", 0L)
                put("commentsCount", 0L)
                put("sharesCount", 0L)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val channelRef = db.collection("channels").document(uid)
            val batch = db.batch()
            batch.set(videoRef, payload)
            batch.update(
                channelRef,
                mapOf(
                    "videosCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(videoRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateVideo(
        videoId: String,
        title: String,
        description: String,
        category: VideoCategory,
        visibility: VideoVisibility,
        thumbnailPreset: ThumbnailPreset,
    ): Result<Unit> {
        var path = "videos/$videoId"
        return try {
            requireUserId()
            require(videoId.isNotBlank()) { "Mã video không hợp lệ." }
            val trimmedTitle = title.trim()
            require(trimmedTitle.length in 3..120) { "Tiêu đề phải từ 3 đến 120 ký tự." }
            val docRef = db.collection("videos").document(videoId)
            path = docRef.path
            val updates = mapOf(
                "title" to trimmedTitle,
                "description" to description.trim().take(2000),
                "category" to category.code,
                "visibility" to visibility.code,
                "thumbnailPreset" to thumbnailPreset.key,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVideo(videoId: String): Result<Unit> {
        var path = "videos/$videoId"
        return try {
            val uid = requireUserId()
            require(videoId.isNotBlank()) { "Mã video không hợp lệ." }
            val videoRef = db.collection("videos").document(videoId)
            path = videoRef.path
            val channelRef = db.collection("channels").document(uid)
            val channelSnap = channelRef.get().await()
            val currentCount = channelSnap.getLong("videosCount") ?: 0L
            val batch = db.batch()
            batch.delete(videoRef)
            if (currentCount > 0L) {
                batch.update(
                    channelRef,
                    mapOf(
                        "videosCount" to FieldValue.increment(-1),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedStarterVideos(channel: Channel): Result<Unit> {
        val starters = listOf(
            Triple(
                "Hướng dẫn tự pha cà phê sữa đá Sài Gòn chuẩn vị quán",
                VideoCategory.AM_THUC,
                ThumbnailPreset.SAIGON_COFFEE,
            ) to Pair("Cách chọn hạt Robusta rang mộc, ủ phin nhôm và căn tỷ lệ sữa đặc cho ly cà phê đậm đà chuẩn vị.", 245L),
            Triple(
                "Tự đóng kệ gỗ để bàn tối giản chỉ với 300k",
                VideoCategory.DIY,
                ThumbnailPreset.WOODCRAFT,
            ) to Pair("Từ chọn gỗ thông ghép thanh, cắt bào đến lắp ráp hoàn chỉnh bàn làm việc gọn gàng cho nhà sáng tạo.", 418L),
            Triple(
                "Một ngày quay vlog tự túc săn mây bình minh Đà Lạt",
                VideoCategory.DU_LICH,
                ThumbnailPreset.DALAT_VLOG,
            ) to Pair("Chia sẻ cách cài đặt máy quay cầm tay, góc máy gimbal và chỉnh màu ấm áp lúc 5h sáng trên đồi thông.", 512L),
        )
        for ((meta, extra) in starters) {
            val result = uploadVideo(
                channel = channel,
                title = meta.first,
                description = extra.first,
                category = meta.second,
                tagsRaw = "tutlam, vietnam, vinaclip",
                visibility = VideoVisibility.PUBLIC,
                durationSeconds = extra.second,
                videoUri = null,
                thumbnailPreset = meta.third,
                thumbnailUri = null,
            )
            if (result.isFailure) return Result.failure(result.exceptionOrNull() ?: Exception("Không thể tạo video mẫu"))
        }
        return Result.success(Unit)
    }

    suspend fun incrementVideoView(videoId: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("videos").document(videoId).update(
                mapOf(
                    "viewsCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "videos/$videoId")
            Result.failure(e)
        }

    suspend fun incrementVideoShare(videoId: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("videos").document(videoId).update(
                mapOf(
                    "sharesCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "videos/$videoId")
            Result.failure(e)
        }

    // --- LIKES ---

    fun observeIsVideoLiked(videoId: String, userId: String): Flow<Boolean> =
        db.collection("videos").document(videoId)
            .collection("likes").document(userId)
            .snapshots()
            .map { it.exists() }
            .catch { error ->
                rethrowPureCancellationOrLog(error, OperationType.GET, "videos/$videoId/likes/$userId", userId)
            }

    suspend fun toggleLike(videoId: String, currentlyLiked: Boolean): Result<Boolean> {
        var path = "videos/$videoId/likes"
        return try {
            val uid = requireUserId()
            val videoRef = db.collection("videos").document(videoId)
            val likeRef = videoRef.collection("likes").document(uid)
            path = likeRef.path
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
                batch.update(
                    videoRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(-1),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.update(
                    videoRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(!currentlyLiked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- COMMENTS ---

    fun observeComments(videoId: String, currentUserId: String): Flow<List<Comment>> =
        db.collection("videos").document(videoId)
            .collection("comments")
            .whereEqualTo("videoId", videoId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<Comment> { it.pinned }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) },
                    )
            }
            .catch { error ->
                rethrowPureCancellationOrLog(error, OperationType.LIST, "videos/$videoId/comments", currentUserId)
            }

    suspend fun postComment(
        video: Video,
        authorName: String,
        authorAvatarUrl: String?,
        content: String,
    ): Result<Unit> {
        var path = "videos/${video.id}/comments"
        return try {
            val uid = requireUserId()
            val trimmed = content.trim()
            require(trimmed.length in 1..600) { "Bình luận phải từ 1 đến 600 ký tự." }
            val videoRef = db.collection("videos").document(video.id)
            val commentRef = videoRef.collection("comments").document()
            path = commentRef.path
            val payload = buildMap<String, Any> {
                put("videoId", video.id)
                put("videoOwnerId", video.ownerId)
                put("authorId", uid)
                put("authorName", authorName.ifBlank { "Người dùng VinaClip" }.take(60))
                if (!authorAvatarUrl.isNullOrBlank()) put("authorAvatarUrl", authorAvatarUrl.take(500))
                put("content", trimmed)
                put("pinned", false)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            val batch = db.batch()
            batch.set(commentRef, payload)
            batch.update(
                videoRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePinComment(videoId: String, commentId: String, currentlyPinned: Boolean): Result<Unit> =
        try {
            requireUserId()
            db.collection("videos").document(videoId)
                .collection("comments").document(commentId)
                .update(
                    mapOf(
                        "pinned" to !currentlyPinned,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "videos/$videoId/comments/$commentId")
            Result.failure(e)
        }

    suspend fun editComment(videoId: String, commentId: String, newContent: String): Result<Unit> =
        try {
            requireUserId()
            val trimmed = newContent.trim()
            require(trimmed.length in 1..600) { "Nội dung bình luận phải từ 1 đến 600 ký tự." }
            db.collection("videos").document(videoId)
                .collection("comments").document(commentId)
                .update(
                    mapOf(
                        "content" to trimmed,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "videos/$videoId/comments/$commentId")
            Result.failure(e)
        }

    suspend fun deleteComment(videoId: String, commentId: String): Result<Unit> =
        try {
            requireUserId()
            val videoRef = db.collection("videos").document(videoId)
            val commentRef = videoRef.collection("comments").document(commentId)
            val videoSnap = videoRef.get().await()
            val currentCount = videoSnap.getLong("commentsCount") ?: 0L
            val batch = db.batch()
            batch.delete(commentRef)
            if (currentCount > 0L) {
                batch.update(
                    videoRef,
                    mapOf(
                        "commentsCount" to FieldValue.increment(-1),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "videos/$videoId/comments/$commentId")
            Result.failure(e)
        }

    // --- FOLLOWING & SAVED ---

    fun observeFollowingChannels(userId: String): Flow<List<FollowingChannel>> =
        db.collection("users").document(userId)
            .collection("following")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FollowingChannel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                rethrowPureCancellationOrLog(error, OperationType.LIST, "users/$userId/following", userId)
            }

    suspend fun toggleFollow(channel: Channel, currentlyFollowing: Boolean): Result<Boolean> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val targetId = channel.ownerId.ifBlank { channel.id }
            require(targetId.isNotBlank()) { "Kênh không hợp lệ." }
            val followRef = db.collection("users").document(uid).collection("following").document(targetId)
            val channelRef = db.collection("channels").document(targetId)
            path = followRef.path
            val batch = db.batch()
            if (currentlyFollowing) {
                batch.delete(followRef)
                batch.update(
                    channelRef,
                    mapOf(
                        "followersCount" to FieldValue.increment(-1),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            } else {
                val payload = buildMap<String, Any> {
                    put("channelId", targetId)
                    put("channelName", channel.displayName.ifBlank { "Kênh Việt" }.take(60))
                    put("channelHandle", channel.handle.ifBlank { "kenh_viet" }.take(32))
                    if (!channel.avatarUrl.isNullOrBlank()) put("channelAvatarUrl", channel.avatarUrl.take(500))
                    put("createdAt", FieldValue.serverTimestamp())
                }
                batch.set(followRef, payload)
                batch.update(
                    channelRef,
                    mapOf(
                        "followersCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(!currentlyFollowing)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeSavedVideos(userId: String): Flow<List<SavedVideo>> =
        db.collection("users").document(userId)
            .collection("savedVideos")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SavedVideo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                rethrowPureCancellationOrLog(error, OperationType.LIST, "users/$userId/savedVideos", userId)
            }

    suspend fun toggleSaveVideo(video: Video, currentlySaved: Boolean): Result<Boolean> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("savedVideos").document(video.id)
            path = ref.path
            if (currentlySaved) {
                ref.delete().await()
            } else {
                val payload = buildMap<String, Any> {
                    put("videoId", video.id)
                    put("title", video.title.take(120))
                    put("channelName", video.channelName.take(60))
                    put("thumbnailPreset", video.thumbnailPreset.take(64))
                    if (!video.thumbnailUri.isNullOrBlank()) put("thumbnailUri", video.thumbnailUri.take(1000))
                    put("durationSeconds", video.durationSeconds.coerceIn(0L, 36000L))
                    put("createdAt", FieldValue.serverTimestamp())
                }
                ref.set(payload).await()
            }
            Result.success(!currentlySaved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun rethrowPureCancellationOrLog(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }
}
