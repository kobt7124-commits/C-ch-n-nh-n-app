package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.Channel
import com.example.data.SavedVideo
import com.example.data.ThumbnailPreset
import com.example.data.UiState
import com.example.data.Video
import com.example.data.VideoCategory
import com.example.data.VideoVisibility
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetricCard
import com.example.ui.components.ViewsBarChart
import com.example.ui.components.VisibilityBadge
import com.example.ui.components.presetDrawableRes
import com.example.util.formatCountVi
import com.example.util.formatDuration
import com.example.util.shareChannelIntent
import com.example.util.shareVideoIntent

@Composable
fun StudioScreen(
    myChannelState: UiState<Channel?>,
    myVideosState: UiState<List<Video>>,
    savedVideosState: UiState<List<SavedVideo>>,
    fallbackDisplayName: String,
    fallbackPhotoUrl: String?,
    onUploadClick: () -> Unit,
    onVideoClick: (String) -> Unit,
    onUpdateChannel: (displayName: String, handle: String, bio: String, bannerPreset: String, onDone: () -> Unit) -> Unit,
    onUpdateVideo: (videoId: String, title: String, description: String, category: VideoCategory, visibility: VideoVisibility, preset: ThumbnailPreset, onDone: () -> Unit) -> Unit,
    onDeleteVideo: (String) -> Unit,
    onShareRecorded: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val channel = (myChannelState as? UiState.Success)?.data
    val myVideos = (myVideosState as? UiState.Success)?.data.orEmpty()
    val savedVideos = (savedVideosState as? UiState.Success)?.data.orEmpty()

    val channelName = channel?.displayName?.ifBlank { fallbackDisplayName } ?: fallbackDisplayName.ifBlank { "Kênh Việt" }
    val channelHandle = channel?.handle?.ifBlank { "kenh_viet" } ?: "kenh_viet"
    val channelBio = channel?.bio.orEmpty()
    val totalViews = remember(myVideos) { myVideos.sumOf { it.viewsCount } }
    val totalLikes = remember(myVideos) { myVideos.sumOf { it.likesCount } }
    val totalComments = remember(myVideos) { myVideos.sumOf { it.commentsCount } }

    var selectedTab by remember { mutableIntStateOf(0) }
    var visibilityFilter by remember { mutableStateOf<VideoVisibility?>(null) }
    var showEditChannelDialog by remember { mutableStateOf(false) }
    var editingVideo by remember { mutableStateOf<Video?>(null) }
    var deletingVideo by remember { mutableStateOf<Video?>(null) }

    val filteredMyVideos = remember(myVideos, visibilityFilter) {
        if (visibilityFilter == null) myVideos else myVideos.filter { it.visibility == visibilityFilter!!.code }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 800.dp),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Channel Banner & Profile Header
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Image(
                    painter = painterResource(presetDrawableRes(channel?.bannerPreset)),
                    contentDescription = "Ảnh bìa kênh",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.25f),
                                1f to MaterialTheme.colorScheme.background,
                            ),
                        ),
                )
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .testTag("studio_sign_out_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Đăng xuất",
                        tint = Color.White,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 110.dp, start = 16.dp, end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ChannelAvatar(
                            name = channelName,
                            avatarUrl = channel?.avatarUrl ?: fallbackPhotoUrl,
                            size = 76.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = channelName,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "@$channelHandle • ${formatCountVi(channel?.followersCount ?: 0L)} theo dõi • ${myVideos.size} video",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (channelBio.isNotBlank()) {
                        Text(
                            text = channelBio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onUploadClick,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_upload_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Đăng video")
                        }
                        OutlinedButton(
                            onClick = { showEditChannelDialog = true },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_edit_channel_button"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sửa kênh")
                        }
                        OutlinedButton(
                            onClick = {
                                shareChannelIntent(context, channelName, channelHandle, channelBio)
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.testTag("studio_share_channel_button"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Chia sẻ kênh", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Studio Sub-Tabs
        item {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Tổng quan") },
                    modifier = Modifier.testTag("studio_tab_overview"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Nội dung (${myVideos.size})") },
                    modifier = Modifier.testTag("studio_tab_content"),
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Đã lưu (${savedVideos.size})") },
                    modifier = Modifier.testTag("studio_tab_saved"),
                )
            }
        }

        when (selectedTab) {
            0 -> {
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            MetricCard(
                                label = "Lượt xem",
                                value = formatCountVi(totalViews),
                                icon = Icons.Rounded.Visibility,
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            MetricCard(
                                label = "Theo dõi",
                                value = formatCountVi(channel?.followersCount ?: 0L),
                                icon = Icons.Rounded.Group,
                                accent = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            MetricCard(
                                label = "Lượt thích",
                                value = formatCountVi(totalLikes),
                                icon = Icons.Rounded.ThumbUp,
                                accent = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f),
                            )
                            MetricCard(
                                label = "Bình luận",
                                value = formatCountVi(totalComments),
                                icon = Icons.Rounded.Forum,
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        ViewsBarChart(videos = myVideos)
                    }
                }
            }
            1 -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = visibilityFilter == null,
                            onClick = { visibilityFilter = null },
                            label = { Text("Tất cả") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                        VideoVisibility.entries.forEach { vis ->
                            FilterChip(
                                selected = visibilityFilter == vis,
                                onClick = { visibilityFilter = if (visibilityFilter == vis) null else vis },
                                label = { Text(vis.labelVi) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }
                    }
                }
                if (filteredMyVideos.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            title = "Chưa có video nào",
                            subtitle = "Đăng video tự làm đầu tiên để bắt đầu xây dựng kênh cá nhân.",
                            primaryActionLabel = "Đăng video mới",
                            onPrimaryAction = onUploadClick,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                } else {
                    items(filteredMyVideos, key = { it.id }) { video ->
                        StudioVideoRowCard(
                            video = video,
                            onOpen = { onVideoClick(video.id) },
                            onEdit = { editingVideo = video },
                            onShare = {
                                shareVideoIntent(context, video.title, video.channelName, video.id, video.videoUri)
                                onShareRecorded(video.id)
                            },
                            onDelete = { deletingVideo = video },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
            2 -> {
                if (savedVideos.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Bookmark,
                            title = "Chưa có video đã lưu",
                            subtitle = "Nhấn nút Lưu lại khi xem video để xem lại dễ dàng tại đây.",
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                } else {
                    items(savedVideos, key = { it.videoId }) { saved ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clickable { onVideoClick(saved.videoId) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(120.dp)
                                        .height(68.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                ) {
                                    if (!saved.thumbnailUri.isNullOrBlank()) {
                                        AsyncImage(
                                            model = saved.thumbnailUri,
                                            contentDescription = saved.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Image(
                                            painter = painterResource(presetDrawableRes(saved.thumbnailPreset)),
                                            contentDescription = saved.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    if (saved.durationSeconds > 0L) {
                                        Text(
                                            text = formatDuration(saved.durationSeconds),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                                .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
                                                .padding(horizontal = 4.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = saved.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = saved.channelName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditChannelDialog) {
        EditChannelDialog(
            initialName = channelName,
            initialHandle = channelHandle,
            initialBio = channelBio,
            initialBanner = channel?.bannerPreset ?: ThumbnailPreset.STUDIO.key,
            onDismiss = { showEditChannelDialog = false },
            onSave = { name, handle, bio, banner ->
                onUpdateChannel(name, handle, bio, banner) {
                    showEditChannelDialog = false
                }
            },
        )
    }

    editingVideo?.let { video ->
        EditVideoDialog(
            video = video,
            onDismiss = { editingVideo = null },
            onSave = { title, desc, cat, vis, preset ->
                onUpdateVideo(video.id, title, desc, cat, vis, preset) {
                    editingVideo = null
                }
            },
        )
    }

    deletingVideo?.let { video ->
        AlertDialog(
            onDismissRequest = { deletingVideo = null },
            title = { Text("Xóa video này?") },
            text = { Text("Video \"${video.title}\" sẽ bị xóa vĩnh viễn khỏi kênh của bạn.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteVideo(video.id)
                        deletingVideo = null
                    },
                ) {
                    Text("Xóa", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingVideo = null }) { Text("Hủy") }
            },
        )
    }
}

@Composable
private fun StudioVideoRowCard(
    video: Video,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .width(124.dp)
                        .height(70.dp)
                        .clip(RoundedCornerShape(10.dp)),
                ) {
                    if (!video.thumbnailUri.isNullOrBlank()) {
                        AsyncImage(
                            model = video.thumbnailUri,
                            contentDescription = video.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Image(
                            painter = painterResource(presetDrawableRes(video.thumbnailPreset)),
                            contentDescription = video.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (video.durationSeconds > 0L) {
                        Text(
                            text = formatDuration(video.durationSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    VisibilityBadge(VideoVisibility.fromCode(video.visibility))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${formatCountVi(video.viewsCount)} xem • ${formatCountVi(video.likesCount)} thích • ${formatCountVi(video.commentsCount)} bình luận",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Chỉnh sửa video", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onShare) {
                        Icon(Icons.Rounded.Share, contentDescription = "Chia sẻ video", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Xóa video",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditChannelDialog(
    initialName: String,
    initialHandle: String,
    initialBio: String,
    initialBanner: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var handle by remember { mutableStateOf(initialHandle) }
    var bio by remember { mutableStateOf(initialBio) }
    var banner by remember { mutableStateOf(initialBanner) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chỉnh sửa kênh cá nhân") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text("Tên kênh") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { if (it.length <= 32) handle = it },
                    label = { Text("Tên định danh (@handle)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 300) bio = it },
                    label = { Text("Giới thiệu kênh") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Ảnh bìa kênh", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThumbnailPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = banner == preset.key,
                            onClick = { banner = preset.key },
                            label = { Text(preset.labelVi) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, handle, bio, banner) }) {
                Text("Lưu thay đổi")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        },
    )
}

@Composable
private fun EditVideoDialog(
    video: Video,
    onDismiss: () -> Unit,
    onSave: (String, String, VideoCategory, VideoVisibility, ThumbnailPreset) -> Unit,
) {
    var title by remember { mutableStateOf(video.title) }
    var description by remember { mutableStateOf(video.description.orEmpty()) }
    var category by remember { mutableStateOf(VideoCategory.fromCode(video.category)) }
    var visibility by remember { mutableStateOf(VideoVisibility.fromCode(video.visibility)) }
    var preset by remember { mutableStateOf(ThumbnailPreset.fromKey(video.thumbnailPreset)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chỉnh sửa video") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Tiêu đề") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 2000) description = it },
                    label = { Text("Mô tả") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Danh mục", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    VideoCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.labelVi) },
                        )
                    }
                }
                Text("Hiển thị", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    VideoVisibility.entries.forEach { vis ->
                        FilterChip(
                            selected = visibility == vis,
                            onClick = { visibility = vis },
                            label = { Text(vis.labelVi) },
                        )
                    }
                }
                Text("Ảnh bìa", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ThumbnailPreset.entries.forEach { p ->
                        FilterChip(
                            selected = preset == p,
                            onClick = { preset = p },
                            label = { Text(p.labelVi) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title, description, category, visibility, preset) }) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        },
    )
}
