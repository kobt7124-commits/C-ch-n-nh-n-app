package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Channel
import com.example.data.FollowingChannel
import com.example.data.UiState
import com.example.data.Video
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.VideoFeedCard
import com.example.util.formatCountVi
import com.example.util.shareVideoIntent

@Composable
fun FollowingScreen(
    currentUserId: String,
    followingState: UiState<List<FollowingChannel>>,
    channelsState: UiState<List<Channel>>,
    videosState: UiState<List<Video>>,
    onToggleFollow: (Channel, Boolean) -> Unit,
    onChannelClick: (String) -> Unit,
    onVideoClick: (String) -> Unit,
    onShareRecorded: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedCreatorId by remember { mutableStateOf<String?>(null) }

    val following = (followingState as? UiState.Success)?.data.orEmpty()
    val followingIds = following.map { it.channelId }.toSet()
    val allChannels = (channelsState as? UiState.Success)?.data.orEmpty()
    val discoverChannels = allChannels.filter { (it.ownerId.ifBlank { it.id }) != currentUserId }
    val allPublicVideos = (videosState as? UiState.Success)?.data.orEmpty()

    val feedVideos = remember(allPublicVideos, followingIds, selectedCreatorId) {
        allPublicVideos.filter { v ->
            if (selectedCreatorId != null) {
                v.ownerId == selectedCreatorId
            } else {
                v.ownerId in followingIds
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 800.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Kênh theo dõi",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Cập nhật video mới nhất từ những nhà sáng tạo bạn yêu thích",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (following.isNotEmpty()) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(following, key = { it.channelId }) { item ->
                        val isSelected = selectedCreatorId == item.channelId
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .width(72.dp)
                                .clickable {
                                    selectedCreatorId = if (isSelected) null else item.channelId
                                },
                        ) {
                            ChannelAvatar(
                                name = item.channelName,
                                avatarUrl = item.channelAvatarUrl,
                                size = if (isSelected) 58.dp else 54.dp,
                            )
                            Text(
                                text = item.channelName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Discover Creators Section
        if (discoverChannels.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Nhà sáng tạo gợi ý",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    discoverChannels.take(8).forEach { channel ->
                        val targetId = channel.ownerId.ifBlank { channel.id }
                        val isFollowing = targetId in followingIds
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable { onChannelClick(targetId) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ChannelAvatar(
                                    name = channel.displayName,
                                    avatarUrl = channel.avatarUrl,
                                    size = 46.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = channel.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Verified,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                    Text(
                                        text = "@${channel.handle} • ${formatCountVi(channel.followersCount)} người theo dõi",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isFollowing) {
                                    OutlinedButton(
                                        onClick = { onToggleFollow(channel, true) },
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.testTag("unfollow_btn_$targetId"),
                                    ) {
                                        Text("Đang theo dõi")
                                    }
                                } else {
                                    Button(
                                        onClick = { onToggleFollow(channel, false) },
                                        shape = MaterialTheme.shapes.small,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                        ),
                                        modifier = Modifier.testTag("follow_btn_$targetId"),
                                    ) {
                                        Text("Theo dõi")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        when {
            followingState is UiState.Loading || videosState is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            feedVideos.isEmpty() -> {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Group,
                        title = if (following.isEmpty()) "Chưa theo dõi kênh nào" else "Chưa có video mới",
                        subtitle = if (following.isEmpty()) {
                            "Nhấn Theo dõi các nhà sáng tạo trong cộng đồng để nhận ngay video tự làm mới nhất."
                        } else {
                            "Các kênh bạn đang theo dõi chưa đăng thêm video công khai."
                        },
                    )
                }
            }
            else -> {
                item {
                    Text(
                        text = "Video từ kênh theo dõi",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                items(feedVideos, key = { it.id }) { video ->
                    VideoFeedCard(
                        video = video,
                        onVideoClick = { onVideoClick(video.id) },
                        onChannelClick = { onChannelClick(video.ownerId) },
                        onShareClick = {
                            shareVideoIntent(
                                context = context,
                                title = video.title,
                                channelName = video.channelName,
                                videoId = video.id,
                                videoUri = video.videoUri,
                            )
                            onShareRecorded(video.id)
                        },
                    )
                }
            }
        }
    }
}
