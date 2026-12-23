package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Channel
import com.example.data.UiState
import com.example.data.Video
import com.example.data.VideoCategory
import com.example.ui.components.BrandWordmark
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.VideoFeedCard
import com.example.util.shareVideoIntent

@Composable
fun HomeScreen(
    videosState: UiState<List<Video>>,
    myChannel: Channel?,
    selectedCategory: VideoCategory?,
    searchQuery: String,
    isBusy: Boolean,
    onSelectCategory: (VideoCategory?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onVideoClick: (String) -> Unit,
    onChannelClick: (String) -> Unit,
    onUploadClick: () -> Unit,
    onStudioClick: () -> Unit,
    onSeedShowcase: () -> Unit,
    onShareRecorded: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showSearch by remember { mutableStateOf(searchQuery.isNotEmpty()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 800.dp),
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BrandWordmark()
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        showSearch = !showSearch
                        if (!showSearch) onSearchQueryChange("")
                    },
                    modifier = Modifier.testTag("home_search_toggle"),
                ) {
                    Icon(
                        imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Tìm kiếm video",
                    )
                }
                IconButton(
                    onClick = onStudioClick,
                    modifier = Modifier.testTag("home_profile_button"),
                ) {
                    ChannelAvatar(
                        name = myChannel?.displayName ?: "VinaClip",
                        avatarUrl = myChannel?.avatarUrl,
                        size = 32.dp,
                    )
                }
            }
        }

        AnimatedVisibility(visible = showSearch) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(stringResource(R.string.hint_search_videos)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Xóa tìm kiếm")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("home_search_input"),
            )
        }

        // Category Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text("Tất cả") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.testTag("category_chip_all"),
            )
            VideoCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(if (selectedCategory == cat) null else cat) },
                    label = { Text(cat.labelVi) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("category_chip_${cat.code}"),
                )
            }
        }

        when (videosState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyStatePanel(
                        title = "Chưa tải được bảng tin",
                        subtitle = videosState.message,
                    )
                }
            }
            is UiState.Success -> {
                val videos = videosState.data
                if (videos.isEmpty()) {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item {
                            EmptyStatePanel(
                                title = if (searchQuery.isNotBlank() || selectedCategory != null) {
                                    "Không tìm thấy video phù hợp"
                                } else {
                                    "Bắt đầu kênh sáng tạo của bạn"
                                },
                                subtitle = if (searchQuery.isNotBlank() || selectedCategory != null) {
                                    "Hãy thử từ khóa khác hoặc chọn danh mục Tất cả."
                                } else {
                                    "Đăng video tự làm đầu tiên của bạn hoặc thêm 3 video mẫu để trải nghiệm đầy đủ bình luận, thích, chia sẻ và thống kê kênh."
                                },
                                primaryActionLabel = "Đăng video đầu tiên",
                                onPrimaryAction = onUploadClick,
                                secondaryContent = if (searchQuery.isBlank() && selectedCategory == null) {
                                    {
                                        OutlinedButton(
                                            onClick = onSeedShowcase,
                                            enabled = !isBusy,
                                            shape = MaterialTheme.shapes.medium,
                                            modifier = Modifier.testTag("seed_showcase_button"),
                                        ) {
                                            if (isBusy) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoAwesome,
                                                    contentDescription = null,
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .padding(end = 2.dp),
                                                )
                                                Text("Thêm 3 video mẫu khám phá")
                                            }
                                        }
                                    }
                                } else null,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                    ) {
                        items(videos, key = { it.id }) { video ->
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
    }
}
