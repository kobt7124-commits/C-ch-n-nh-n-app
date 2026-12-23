package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.Channel
import com.example.data.Comment
import com.example.data.UiState
import com.example.data.Video
import com.example.data.VideoCategory
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.VideoThumbnail
import com.example.util.formatCountVi
import com.example.util.formatDuration
import com.example.util.formatRelativeTimeVi
import com.example.util.shareVideoIntent
import kotlinx.coroutines.delay

@Composable
fun VideoDetailScreen(
    currentUserId: String,
    videoState: UiState<Video?>,
    commentsState: UiState<List<Comment>>,
    isLiked: Boolean,
    isSaved: Boolean,
    followingIds: Set<String>,
    channels: List<Channel>,
    onBack: () -> Unit,
    onChannelClick: (String) -> Unit,
    onToggleLike: (String, Boolean) -> Unit,
    onToggleSave: (Video, Boolean) -> Unit,
    onToggleFollow: (Channel, Boolean) -> Unit,
    onShareRecorded: (String) -> Unit,
    onPostComment: (Video, String, () -> Unit) -> Unit,
    onTogglePinComment: (String, String, Boolean) -> Unit,
    onEditComment: (String, String, String, () -> Unit) -> Unit,
    onDeleteComment: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var commentDraft by remember { mutableStateOf("") }
    var expandDescription by remember { mutableStateOf(false) }
    var editingComment by remember { mutableStateOf<Comment?>(null) }
    var editingText by remember { mutableStateOf("") }

    when (videoState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStatePanel(
                    title = "Không tải được video",
                    subtitle = videoState.message,
                    primaryActionLabel = "Quay lại",
                    onPrimaryAction = onBack,
                )
            }
        }
        is UiState.Success -> {
            val video = videoState.data
            if (video == null) {
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyStatePanel(
                        title = "Video không tồn tại",
                        subtitle = "Video này có thể đã bị xóa hoặc chuyển sang chế độ riêng tư.",
                        primaryActionLabel = "Quay lại",
                        onPrimaryAction = onBack,
                    )
                }
                return
            }

            val isOwner = video.ownerId == currentUserId
            val isFollowing = video.ownerId in followingIds
            val matchedChannel = channels.firstOrNull { (it.ownerId.ifBlank { it.id }) == video.ownerId }
                ?: Channel(
                    id = video.ownerId,
                    ownerId = video.ownerId,
                    displayName = video.channelName,
                    handle = video.channelHandle,
                    avatarUrl = video.channelAvatarUrl,
                )
            val comments = (commentsState as? UiState.Success)?.data.orEmpty()

            Column(
                modifier = modifier
                    .fillMaxSize()
                    .widthIn(max = 800.dp),
            ) {
                // Video Player Area
                VideoPlayerBox(
                    video = video,
                    onBack = onBack,
                )

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Title & Expandable Description
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandDescription = !expandDescription },
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = video.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "${formatCountVi(video.viewsCount)} lượt xem • ${formatRelativeTimeVi(video.createdAt)} • ${VideoCategory.fromCode(video.category).labelVi}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = if (expandDescription) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Mở rộng mô tả",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            AnimatedVisibility(visible = expandDescription) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = video.description.orEmpty().ifBlank { "Nhà sáng tạo chưa thêm mô tả chi tiết cho video này." },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (video.tags.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            video.tags.forEach { tag ->
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                                ) {
                                                    Text(
                                                        text = "#$tag",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Engagement Actions Row
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            EngagementPill(
                                icon = if (isLiked) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbUpOffAlt,
                                label = "${formatCountVi(video.likesCount)} Thích",
                                active = isLiked,
                                onClick = { onToggleLike(video.id, isLiked) },
                                testTag = "video_like_button",
                            )
                            EngagementPill(
                                icon = Icons.Rounded.Share,
                                label = "Chia sẻ (${formatCountVi(video.sharesCount)})",
                                active = false,
                                onClick = {
                                    shareVideoIntent(
                                        context = context,
                                        title = video.title,
                                        channelName = video.channelName,
                                        videoId = video.id,
                                        videoUri = video.videoUri,
                                    )
                                    onShareRecorded(video.id)
                                },
                                testTag = "video_share_button",
                            )
                            EngagementPill(
                                icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                label = if (isSaved) "Đã lưu" else "Lưu lại",
                                active = isSaved,
                                onClick = { onToggleSave(video, isSaved) },
                                testTag = "video_save_button",
                            )
                        }
                    }

                    // Channel Strip
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onChannelClick(video.ownerId) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ChannelAvatar(
                                    name = video.channelName,
                                    avatarUrl = video.channelAvatarUrl,
                                    size = 44.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = video.channelName,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Verified,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                    Text(
                                        text = "@${video.channelHandle} • ${formatCountVi(matchedChannel.followersCount)} theo dõi",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (!isOwner) {
                                    if (isFollowing) {
                                        OutlinedButton(
                                            onClick = { onToggleFollow(matchedChannel, true) },
                                            shape = MaterialTheme.shapes.small,
                                        ) {
                                            Text("Đang theo dõi")
                                        }
                                    } else {
                                        Button(
                                            onClick = { onToggleFollow(matchedChannel, false) },
                                            shape = MaterialTheme.shapes.small,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                            ),
                                            modifier = Modifier.testTag("detail_follow_button"),
                                        ) {
                                            Text("Theo dõi")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }

                    // Comments Header
                    item {
                        Text(
                            text = "Bình luận (${formatCountVi(comments.size.toLong())})",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    if (commentsState is UiState.Loading) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) { CircularProgressIndicator(modifier = Modifier.size(28.dp)) }
                        }
                    } else if (comments.isEmpty()) {
                        item {
                            Text(
                                text = "Chưa có bình luận nào. Hãy là người đầu tiên chia sẻ cảm nhận!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    } else {
                        items(comments, key = { it.id }) { comment ->
                            CommentItemCard(
                                comment = comment,
                                isAuthor = comment.authorId == currentUserId,
                                isVideoOwner = isOwner,
                                onTogglePin = { onTogglePinComment(video.id, comment.id, comment.pinned) },
                                onEdit = {
                                    editingComment = comment
                                    editingText = comment.content
                                },
                                onDelete = { onDeleteComment(video.id, comment.id) },
                            )
                        }
                    }
                }

                // Inline Comment Composer
                Surface(
                    tonalElevation = 3.dp,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { if (it.length <= 600) commentDraft = it },
                            placeholder = { Text(stringResource(R.string.hint_write_comment)) },
                            singleLine = false,
                            maxLines = 3,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("comment_input"),
                        )
                        IconButton(
                            onClick = {
                                val text = commentDraft.trim()
                                if (text.isNotEmpty()) {
                                    onPostComment(video, text) {
                                        commentDraft = ""
                                    }
                                }
                            },
                            enabled = commentDraft.isNotBlank(),
                            modifier = Modifier.testTag("send_comment_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Gửi bình luận",
                                tint = if (commentDraft.isNotBlank()) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Edit Comment Dialog
            if (editingComment != null) {
                AlertDialog(
                    onDismissRequest = { editingComment = null },
                    title = { Text("Chỉnh sửa bình luận") },
                    text = {
                        OutlinedTextField(
                            value = editingText,
                            onValueChange = { if (it.length <= 600) editingText = it },
                            minLines = 2,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val c = editingComment ?: return@TextButton
                                val trimmed = editingText.trim()
                                if (trimmed.isNotEmpty()) {
                                    onEditComment(video.id, c.id, trimmed) { editingComment = null }
                                }
                            },
                        ) { Text("Lưu") }
                    },
                    dismissButton = {
                        TextButton(onClick = { editingComment = null }) { Text("Hủy") }
                    },
                )
            }
        }
    }
}

@Composable
private fun VideoPlayerBox(
    video: Video,
    onBack: () -> Unit,
) {
    val hasPlayableUri = !video.videoUri.isNullOrBlank()
    var previewPlaying by remember(video.id) { mutableStateOf(false) }
    var previewProgress by remember(video.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(previewPlaying, video.id) {
        if (!hasPlayableUri && previewPlaying) {
            val totalSec = video.durationSeconds.coerceAtLeast(30L).toFloat()
            while (previewPlaying && previewProgress < 1f) {
                delay(250L)
                previewProgress = (previewProgress + (0.25f / totalSec)).coerceAtMost(1f)
            }
            if (previewProgress >= 1f) previewPlaying = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black),
    ) {
        if (hasPlayableUri) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        val controller = MediaController(ctx)
                        controller.setAnchorView(this)
                        setMediaController(controller)
                        setVideoURI(Uri.parse(video.videoUri))
                        setOnPreparedListener { mp ->
                            mp.isLooping = false
                            start()
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { previewPlaying = !previewPlaying },
            ) {
                VideoThumbnail(
                    thumbnailUri = video.thumbnailUri,
                    thumbnailPreset = video.thumbnailPreset,
                    durationSeconds = 0L,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f)),
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(62.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (previewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (previewPlaying) "Tạm dừng" else "Phát xem trước",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Xem trước ảnh bìa",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                        Text(
                            text = "${formatDuration((previewProgress * video.durationSeconds).toLong())} / ${formatDuration(video.durationSeconds)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { previewProgress },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Back button overlay with guaranteed 48dp touch target
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.48f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("video_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = Color.White,
                )
            }
        }
    }
}

@Composable
private fun EngagementPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun CommentItemCard(
    comment: Comment,
    isAuthor: Boolean,
    isVideoOwner: Boolean,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (comment.pinned) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            ChannelAvatar(
                name = comment.authorName,
                avatarUrl = comment.authorAvatarUrl,
                size = 34.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (comment.pinned) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Đã ghim bởi chủ kênh",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = comment.authorName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = formatRelativeTimeVi(comment.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = comment.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (isVideoOwner || isAuthor) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isVideoOwner) {
                        IconButton(onClick = onTogglePin) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = if (comment.pinned) "Bỏ ghim bình luận" else "Ghim bình luận",
                                tint = if (comment.pinned) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (isAuthor) {
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Sửa bình luận",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Xóa bình luận",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
