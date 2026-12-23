package com.example.util

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.google.firebase.Timestamp
import java.util.Locale
import kotlin.math.abs

fun formatCountVi(count: Long): String = when {
    count >= 1_000_000L -> String.format(Locale.US, "%.1f Tr", count / 1_000_000.0).replace('.', ',')
    count >= 1_000L -> String.format(Locale.US, "%.1f N", count / 1_000.0).replace('.', ',')
    else -> count.toString()
}

fun formatDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val h = safe / 3600L
    val m = (safe % 3600L) / 60L
    val s = safe % 60L
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

fun formatRelativeTimeVi(timestamp: Timestamp?): String {
    val ts = timestamp ?: return "Vừa xong"
    val nowMs = System.currentTimeMillis()
    val diffSec = ((nowMs - ts.toDate().time) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Vừa xong"
        diffSec < 3600L -> "${diffSec / 60L} phút trước"
        diffSec < 86400L -> "${diffSec / 3600L} giờ trước"
        diffSec < 604800L -> "${diffSec / 86400L} ngày trước"
        diffSec < 2592000L -> "${diffSec / 604800L} tuần trước"
        diffSec < 31536000L -> "${diffSec / 2592000L} tháng trước"
        else -> "${abs(diffSec / 31536000L)} năm trước"
    }
}

fun sanitizeHandle(raw: String, fallbackUid: String): String {
    val cleaned = raw
        .lowercase(Locale.US)
        .replace(Regex("[^a-z0-9._-]"), "")
        .take(24)
    return if (cleaned.length >= 3) {
        cleaned
    } else {
        "kenh_${fallbackUid.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "").take(8).ifBlank { "viet" }}"
    }
}

fun readVideoDurationSeconds(context: Context, uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        (durationMs / 1000L).coerceIn(0L, 36000L)
    } catch (_: Exception) {
        0L
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
    }
}

fun shareVideoIntent(context: Context, title: String, channelName: String, videoId: String, videoUri: String?) {
    val linkLine = if (!videoUri.isNullOrBlank() && videoUri.startsWith("https://")) {
        "\nLiên kết: $videoUri"
    } else {
        "\nMã video VinaClip: $videoId"
    }
    val text = "Xem video \"$title\" của kênh $channelName trên VinaClip!$linkLine"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Chia sẻ video qua"))
}

fun shareChannelIntent(context: Context, displayName: String, handle: String, bio: String?) {
    val bioLine = if (!bio.isNullOrBlank()) "\n$bio" else ""
    val text = "Theo dõi kênh $displayName (@$handle) trên VinaClip!$bioLine"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, displayName)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Chia sẻ kênh qua"))
}
