package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Channel
import com.example.data.Comment
import com.example.data.FollowingChannel
import com.example.data.SavedVideo
import com.example.data.ThumbnailPreset
import com.example.data.UiState
import com.example.data.Video
import com.example.data.VideoCategory
import com.example.data.VideoVisibility
import com.example.data.VinaClipRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class VinaClipViewModel(
    private val repository: VinaClipRepository,
    val currentUserId: String,
    val currentUserDisplayName: String,
    val currentUserPhotoUrl: String?,
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow<VideoCategory?>(null)
    val selectedCategory: StateFlow<VideoCategory?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _activeVideoId = MutableStateFlow<String?>(null)
    private val _activeChannelId = MutableStateFlow<String?>(null)

    private val countedViews = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            repository.ensureMyChannel(
                defaultDisplayName = currentUserDisplayName,
                avatarUrl = currentUserPhotoUrl,
            )
        }
    }

    val myChannelState: StateFlow<UiState<Channel?>> =
        repository.observeMyChannel(currentUserId)
            .map<Channel?, UiState<Channel?>> { UiState.Success(it) }
            .unwrapFirestoreErrors("Không thể tải thông tin kênh")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val discoverableChannelsState: StateFlow<UiState<List<Channel>>> =
        repository.observeDiscoverableChannels(currentUserId)
            .map<List<Channel>, UiState<List<Channel>>> { UiState.Success(it) }
            .unwrapFirestoreErrors("Không thể tải danh sách kênh")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val publicVideosState: StateFlow<UiState<List<Video>>> =
        repository.observePublicVideos(currentUserId)
            .map<List<Video>, UiState<List<Video>>> { UiState.Success(it) }
            .unwrapFirestoreErrors("Không thể tải bảng tin video")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val myVideosState: StateFlow<UiState<List<Video>>> =
        repository.observeMyVideos(currentUserId)
            .map<List<Video>, UiState<List<Video>>> { UiState.Success(it) }
            .unwrapFirestoreErrors("Không thể tải video của kênh")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val followingState: StateFlow<UiState<List<FollowingChannel>>> =
        repository.observeFollowingChannels(currentUserId)
            .map<List<FollowingChannel>, UiState<List<FollowingChannel>>> { UiState.Success(it) }
            .unwrapFirestoreErrors("Không thể tải danh sách theo dõi")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val savedVideosState: StateFlow<UiState<List<SavedVideo>>> =
        repository.observeSavedVideos(currentUserId)
            .map<List<SavedVideo>, UiState<List<SavedVideo>>> { UiState.Success(it) }
            .unwrapFirestoreErrors("Không thể tải video đã lưu")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val filteredPublicVideos: StateFlow<UiState<List<Video>>> = combine(
        publicVideosState,
        _selectedCategory,
        _searchQuery,
    ) { state, category, query ->
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> {
                val q = query.trim().lowercase()
                val filtered = state.data.filter { video ->
                    val matchesCategory = category == null || video.category == category.code
                    val matchesQuery = q.isEmpty() ||
                        video.title.lowercase().contains(q) ||
                        video.channelName.lowercase().contains(q) ||
                        video.tags.any { it.lowercase().contains(q) }
                    matchesCategory && matchesQuery
                }
                UiState.Success(filtered)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeVideoState: StateFlow<UiState<Video?>> = _activeVideoId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) {
                flowOf(UiState.Success(null))
            } else {
                repository.observeVideo(id, currentUserId)
                    .map<Video?, UiState<Video?>> { UiState.Success(it) }
                    .unwrapFirestoreErrors("Không thể tải chi tiết video")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeCommentsState: StateFlow<UiState<List<Comment>>> = _activeVideoId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeComments(id, currentUserId)
                    .map<List<Comment>, UiState<List<Comment>>> { UiState.Success(it) }
                    .unwrapFirestoreErrors("Không thể tải bình luận")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeVideoLiked: StateFlow<Boolean> = _activeVideoId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) {
                flowOf(false)
            } else {
                repository.observeIsVideoLiked(id, currentUserId)
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(false)
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val activeChannelState: StateFlow<UiState<Channel?>> = _activeChannelId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) {
                flowOf(UiState.Success(null))
            } else {
                repository.observeChannel(id, currentUserId)
                    .map<Channel?, UiState<Channel?>> { UiState.Success(it) }
                    .unwrapFirestoreErrors("Không thể tải thông tin kênh")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun selectCategory(category: VideoCategory?) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openVideo(videoId: String) {
        _activeVideoId.value = videoId
        if (countedViews.add(videoId)) {
            viewModelScope.launch {
                repository.incrementVideoView(videoId)
            }
        }
    }

    fun openChannel(channelId: String) {
        _activeChannelId.value = channelId
    }

    fun uploadVideo(
        title: String,
        description: String,
        category: VideoCategory,
        tagsRaw: String,
        visibility: VideoVisibility,
        durationSeconds: Long,
        videoUri: String?,
        thumbnailPreset: ThumbnailPreset,
        thumbnailUri: String?,
        onUploaded: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val channel = (myChannelState.value as? UiState.Success)?.data ?: Channel(
                id = currentUserId,
                ownerId = currentUserId,
                displayName = currentUserDisplayName.ifBlank { "Kênh Việt" },
                handle = "kenh_viet",
                avatarUrl = currentUserPhotoUrl,
            )
            val result = repository.uploadVideo(
                channel = channel,
                title = title,
                description = description,
                category = category,
                tagsRaw = tagsRaw,
                visibility = visibility,
                durationSeconds = durationSeconds,
                videoUri = videoUri,
                thumbnailPreset = thumbnailPreset,
                thumbnailUri = thumbnailUri,
            )
            _isBusy.value = false
            result.onSuccess { id ->
                _messages.tryEmit("Đã đăng video thành công!")
                onUploaded(id)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Không thể đăng video.")
            }
        }
    }

    fun seedStarterShowcase() {
        viewModelScope.launch {
            _isBusy.value = true
            val channel = (myChannelState.value as? UiState.Success)?.data ?: Channel(
                id = currentUserId,
                ownerId = currentUserId,
                displayName = currentUserDisplayName.ifBlank { "Kênh Việt" },
                handle = "kenh_viet",
                avatarUrl = currentUserPhotoUrl,
            )
            val result = repository.seedStarterVideos(channel)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Đã thêm 3 video mẫu vào kênh của bạn!")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Không thể tạo video mẫu.")
            }
        }
    }

    fun updateVideo(
        videoId: String,
        title: String,
        description: String,
        category: VideoCategory,
        visibility: VideoVisibility,
        thumbnailPreset: ThumbnailPreset,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateVideo(videoId, title, description, category, visibility, thumbnailPreset)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Đã cập nhật video.")
                onDone()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Không thể cập nhật video.")
            }
        }
    }

    fun deleteVideo(videoId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteVideo(videoId)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Đã xóa video khỏi kênh.")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Không thể xóa video.")
            }
        }
    }

    fun updateChannelProfile(
        displayName: String,
        handle: String,
        bio: String,
        bannerPreset: String,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateChannelProfile(displayName, handle, bio, bannerPreset)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Đã lưu thay đổi kênh.")
                onDone()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Không thể cập nhật kênh.")
            }
        }
    }

    fun toggleLike(videoId: String, currentlyLiked: Boolean) {
        viewModelScope.launch {
            repository.toggleLike(videoId, currentlyLiked)
                .onFailure { err ->
                    _messages.tryEmit(err.message ?: "Không thể thả thích lúc này.")
                }
        }
    }

    fun recordShare(videoId: String) {
        viewModelScope.launch {
            repository.incrementVideoShare(videoId)
        }
    }

    fun toggleFollow(channel: Channel, currentlyFollowing: Boolean) {
        val targetId = channel.ownerId.ifBlank { channel.id }
        if (targetId == currentUserId) {
            _messages.tryEmit("Bạn đang xem kênh của chính mình.")
            return
        }
        viewModelScope.launch {
            repository.toggleFollow(channel, currentlyFollowing)
                .onSuccess { isNowFollowing ->
                    _messages.tryEmit(
                        if (isNowFollowing) "Đã theo dõi ${channel.displayName}"
                        else "Đã bỏ theo dõi ${channel.displayName}",
                    )
                }
                .onFailure { err ->
                    _messages.tryEmit(err.message ?: "Không thể thay đổi trạng thái theo dõi.")
                }
        }
    }

    fun toggleSaveVideo(video: Video, currentlySaved: Boolean) {
        viewModelScope.launch {
            repository.toggleSaveVideo(video, currentlySaved)
                .onSuccess { isNowSaved ->
                    _messages.tryEmit(if (isNowSaved) "Đã lưu video vào danh sách." else "Đã bỏ lưu video.")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.message ?: "Không thể lưu video.")
                }
        }
    }

    fun postComment(video: Video, content: String, onPosted: () -> Unit = {}) {
        viewModelScope.launch {
            val myChannel = (myChannelState.value as? UiState.Success)?.data
            val authorName = myChannel?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName
            val authorAvatar = myChannel?.avatarUrl ?: currentUserPhotoUrl
            repository.postComment(video, authorName, authorAvatar, content)
                .onSuccess {
                    _messages.tryEmit("Đã đăng bình luận.")
                    onPosted()
                }
                .onFailure { err ->
                    _messages.tryEmit(err.message ?: "Không thể gửi bình luận.")
                }
        }
    }

    fun togglePinComment(videoId: String, commentId: String, currentlyPinned: Boolean) {
        viewModelScope.launch {
            repository.togglePinComment(videoId, commentId, currentlyPinned)
                .onSuccess {
                    _messages.tryEmit(if (!currentlyPinned) "Đã ghim bình luận." else "Đã bỏ ghim bình luận.")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.message ?: "Không thể ghim bình luận.")
                }
        }
    }

    fun editComment(videoId: String, commentId: String, newContent: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.editComment(videoId, commentId, newContent)
                .onSuccess {
                    _messages.tryEmit("Đã sửa bình luận.")
                    onDone()
                }
                .onFailure { err ->
                    _messages.tryEmit(err.message ?: "Không thể sửa bình luận.")
                }
        }
    }

    fun deleteComment(videoId: String, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(videoId, commentId)
                .onSuccess { _messages.tryEmit("Đã xóa bình luận.") }
                .onFailure { err -> _messages.tryEmit(err.message ?: "Không thể xóa bình luận.") }
        }
    }

    private fun <T> kotlinx.coroutines.flow.Flow<UiState<T>>.unwrapFirestoreErrors(
        fallbackMessage: String,
    ): kotlinx.coroutines.flow.Flow<UiState<T>> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        emit(UiState.Error(root.message ?: fallbackMessage))
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5000L
    }
}
