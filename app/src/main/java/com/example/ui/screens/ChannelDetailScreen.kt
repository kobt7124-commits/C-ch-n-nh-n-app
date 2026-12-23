package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Channel
import com.example.data.UiState
import com.example.data.Video
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.VideoFeedCard
import com.example.ui.components.presetDrawableRes
import com.example.util.formatCountVi
import com.example.util.shareChannelIntent
import com.example.util.shareVideoIntent

@Composable
fun ChannelDetailScreen(
    currentUserId: String,
    channelState: UiState<Channel?>,
    publicVideosState: UiState<List<Video>>,
    followingIds: Set<String>,
    onBack: () -> Unit,
    onToggleFollow: (Channel, Boolean) -> Unit,
    onVideoClick: (String) -> Unit,
    onShareRecorded: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    when (channelState) {
        is UiState.Loading -> Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> Box(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            EmptyStatePanel(
                title = "Không tải được kênh",
                subtitle = channelState.message,
                primaryActionLabel = "Quay lại",
                onPrimaryAction = onBack,
            )
        }
        is UiState.Success -> {
            val channel = channelState.data
            if (channel == null) {
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyStatePanel(
                        title = "Không tìm thấy kênh",
                        subtitle = "Kênh nhà sáng tạo này hiện không khả dụng.",
                        primaryActionLabel = "Quay lại",
                        onPrimaryAction = onBack,
                    )
                }
                return
            }

            val channelOwnerId = channel.ownerId.ifBlank { channel.id }
            val isOwner = channelOwnerId == currentUserId
            val isFollowing = channelOwnerId in followingIds
            val channelVideos = (publicVideosState as? UiState.Success)?.data
                .orEmpty()
                .filter { it.ownerId == channelOwnerId }

            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .widthIn(max = 800.dp),
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(presetDrawableRes(channel.bannerPreset)),
                            contentDescription = "Ảnh bìa kênh",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .background(
                                    Brush.verticalGradient(
                                        0f to Color.Black.copy(alpha = 0.25f),
                                        1f to MaterialTheme.colorScheme.background,
                                    ),
                                ),
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.45f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp),
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Quay lại",
                                    tint = Color.White,
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 118.dp, start = 16.dp, end = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                ChannelAvatar(
                                    name = channel.displayName,
                                    avatarUrl = channel.avatarUrl,
                                    size = 76.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = channel.displayName,
                                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Verified,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Text(
                                        text = "@${channel.handle} • ${formatCountVi(channel.followersCount)} theo dõi • ${channelVideos.size} video",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (!channel.bio.isNullOrBlank()) {
                                Text(
                                    text = channel.bio,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (!isOwner) {
                                    if (isFollowing) {
                                        OutlinedButton(
                                            onClick = { onToggleFollow(channel, true) },
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Đang theo dõi") }
                                    } else {
                                        Button(
                                            onClick = { onToggleFollow(channel, false) },
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Theo dõi kênh") }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { shareChannelIntent(context, channel.displayName, channel.handle, channel.bio) },
                                    shape = MaterialTheme.shapes.small,
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Chia sẻ")
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Video công khai (${channelVideos.size})",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                if (channelVideos.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            title = "Chưa có video công khai",
                            subtitle = "Kênh này chưa đăng video công khai nào.",
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                } else {
                    items(channelVideos, key = { it.id }) { video ->
                        VideoFeedCard(
                            video = video,
                            onVideoClick = { onVideoClick(video.id) },
                            onChannelClick = {},
                            onShareClick = {
                                shareVideoIntent(context, video.title, video.channelName, video.id, video.videoUri)
                                onShareRecorded(video.id)
                            },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }
}
