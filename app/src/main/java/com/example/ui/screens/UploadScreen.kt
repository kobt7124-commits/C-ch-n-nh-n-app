package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.ThumbnailPreset
import com.example.data.VideoCategory
import com.example.data.VideoVisibility
import com.example.ui.components.presetDrawableRes
import com.example.util.formatDuration
import com.example.util.readVideoDurationSeconds

@Composable
fun UploadScreen(
    isBusy: Boolean,
    onPublish: (
        title: String,
        description: String,
        category: VideoCategory,
        tagsRaw: String,
        visibility: VideoVisibility,
        durationSeconds: Long,
        videoUri: String?,
        thumbnailPreset: ThumbnailPreset,
        thumbnailUri: String?,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var tagsRaw by remember { mutableStateOf("tutlam, sangtao") }
    var externalVideoUrl by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(VideoCategory.DIY) }
    var selectedVisibility by remember { mutableStateOf(VideoVisibility.PUBLIC) }
    var selectedPreset by remember { mutableStateOf(ThumbnailPreset.WOODCRAFT) }
    var pickedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var pickedThumbUri by remember { mutableStateOf<Uri?>(null) }
    var detectedDurationSec by remember { mutableLongStateOf(0L) }
    var manualDurationMin by remember { mutableStateOf("3") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            pickedVideoUri = uri
            detectedDurationSec = readVideoDurationSeconds(context, uri)
            if (detectedDurationSec > 0L) {
                manualDurationMin = ((detectedDurationSec + 59L) / 60L).coerceAtLeast(1L).toString()
            }
        }
    }

    val thumbPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            pickedThumbUri = uri
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Đăng video mới",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Chọn video tự làm từ thiết bị bằng Trình chọn ảnh/video an toàn (không cần cấp quyền bộ nhớ).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Video Source Picker & Live Preview
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (pickedVideoUri != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    val controller = MediaController(ctx)
                                    controller.setAnchorView(this)
                                    setMediaController(controller)
                                    setVideoURI(pickedVideoUri)
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = false
                                        seekTo(1)
                                    }
                                }
                            },
                            update = { view ->
                                if (view.tag != pickedVideoUri.toString()) {
                                    view.tag = pickedVideoUri.toString()
                                    view.setVideoURI(pickedVideoUri)
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Đã chọn video (${formatDuration(detectedDurationSec)})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                )
                            },
                        ) {
                            Text("Đổi video")
                        }
                    }
                } else {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                )
                            }
                            .testTag("pick_video_button"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideoFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp),
                            )
                            Text(
                                text = "Chọn video từ thư viện",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Hỗ trợ MP4, MOV, MKV • Xem trước ngay tại đây",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = externalVideoUrl,
                    onValueChange = { externalVideoUrl = it },
                    label = { Text("Liên kết video trực tuyến HTTPS (tùy chọn)") },
                    placeholder = { Text("https://.../video.mp4") },
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Thumbnail Section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Ảnh bìa video",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedButton(
                    onClick = {
                        thumbPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    modifier = Modifier.testTag("pick_thumbnail_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chọn ảnh riêng")
                }
            }

            if (pickedThumbUri != null) {
                AsyncImage(
                    model = pickedThumbUri,
                    contentDescription = "Ảnh bìa đã chọn",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(14.dp)),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ThumbnailPreset.entries.forEach { preset ->
                    val isSelected = pickedThumbUri == null && selectedPreset == preset
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .width(128.dp)
                            .clickable {
                                pickedThumbUri = null
                                selectedPreset = preset
                            },
                    ) {
                        Column {
                            Image(
                                painter = painterResource(presetDrawableRes(preset.key)),
                                contentDescription = preset.labelVi,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(70.dp),
                            )
                            Text(
                                text = preset.labelVi,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Metadata Fields
        OutlinedTextField(
            value = title,
            onValueChange = {
                if (it.length <= 120) title = it
                validationError = null
            },
            label = { Text("Tiêu đề video *") },
            placeholder = { Text("VD: Tự làm đèn bàn gỗ tối giản tại nhà") },
            supportingText = { Text("${title.length}/120 ký tự") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("upload_title_input"),
        )

        OutlinedTextField(
            value = description,
            onValueChange = { if (it.length <= 2000) description = it },
            label = { Text("Mô tả nội dung") },
            placeholder = { Text("Chia sẻ nguyên liệu, các bước thực hiện và ghi chú hữu ích cho người xem...") },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("upload_description_input"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = tagsRaw,
                onValueChange = { tagsRaw = it },
                label = { Text("Thẻ chủ đề (tags)") },
                placeholder = { Text("tutlam, diy, saigon") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            if (detectedDurationSec == 0L) {
                OutlinedTextField(
                    value = manualDurationMin,
                    onValueChange = { manualDurationMin = it.filter(Char::isDigit).take(3) },
                    label = { Text("Phút") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.width(86.dp),
                )
            }
        }

        // Category Selection
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Danh mục",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VideoCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.labelVi) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }
        }

        // Visibility Selection
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Chế độ hiển thị",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            VideoVisibility.entries.forEach { vis ->
                val selected = selectedVisibility == vis
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedVisibility = vis },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { selectedVisibility = vis },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = vis.labelVi,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                text = vis.descriptionVi,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (!validationError.isNullOrBlank()) {
            Text(
                text = validationError.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Button(
            onClick = {
                val trimmedTitle = title.trim()
                val cleanedUrl = externalVideoUrl.trim()
                when {
                    trimmedTitle.length < 3 -> validationError = "Vui lòng nhập tiêu đề video tối thiểu 3 ký tự."
                    cleanedUrl.isNotEmpty() && !cleanedUrl.startsWith("https://") ->
                        validationError = "Liên kết video trực tuyến phải bắt đầu bằng https://"
                    else -> {
                        val finalVideoUri = when {
                            cleanedUrl.isNotEmpty() -> cleanedUrl
                            pickedVideoUri != null -> pickedVideoUri.toString()
                            else -> null
                        }
                        val finalDuration = if (detectedDurationSec > 0L) {
                            detectedDurationSec
                        } else {
                            (manualDurationMin.toLongOrNull() ?: 3L).coerceIn(1L, 300L) * 60L
                        }
                        onPublish(
                            trimmedTitle,
                            description,
                            selectedCategory,
                            tagsRaw,
                            selectedVisibility,
                            finalDuration,
                            finalVideoUri,
                            selectedPreset,
                            pickedThumbUri?.toString(),
                        )
                    }
                }
            },
            enabled = !isBusy,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("publish_video_button"),
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.5.dp,
                )
            } else {
                Icon(imageVector = Icons.Rounded.CloudUpload, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Đăng video lên kênh", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
