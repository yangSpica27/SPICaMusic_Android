package me.spica27.spicamusic.ui.basic_widget

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Preview(name = "歌曲行 · 浅色", widthDp = 393, heightDp = 800, showBackground = true)
@Preview(
    name = "歌曲行 · 深色",
    widthDp = 393,
    heightDp = 800,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Preview(name = "歌曲行 · 小屏大字体", widthDp = 320, heightDp = 1000, fontScale = 1.3f)
@Composable
private fun SongRowStatesPreview() {
    SongRowPreviewTheme {
        SongRowPreviewGallery()
    }
}

/** 多状态共用同一组数据，供 Preview 和设备上的视觉检查使用。 */
@Composable
internal fun SongRowPreviewGallery(modifier: Modifier = Modifier) {
    val sample =
        SongRowContent(
            title = AnnotatedString("夜航星"),
            subtitle = AnnotatedString("示例艺人 · 示例专辑"),
            durationText = "4:28",
        )
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "歌曲行 · 状态与插槽",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(16.dp),
        )
        SongRow(
            content = sample.copy(title = AnnotatedString("普通歌曲 · 缺失封面")),
            onClick = {},
            trailingContent = { SongRowMoreButton(onClick = {}) },
        )
        SongRow(
            content = sample.copy(title = AnnotatedString("当前播放")),
            playback = SongRowPlayback.CurrentPlaying,
            onClick = {},
            trailingContent = { SongRowMoreButton(onClick = {}) },
        )
        SongRow(
            content = sample.copy(title = AnnotatedString("当前暂停 · 保留高亮")),
            playback = SongRowPlayback.CurrentPaused,
            onClick = {},
            trailingContent = { SongRowMoreButton(onClick = {}) },
        )
        HorizontalDivider()
        SongRow(
            content = sample.copy(title = AnnotatedString("多选 · 未选中")),
            selection = SongRowSelection.MultiSelect(false),
            onClick = {},
        )
        SongRow(
            content = sample.copy(title = AnnotatedString("多选 · 已选中的当前曲目")),
            selection = SongRowSelection.MultiSelect(true),
            playback = SongRowPlayback.CurrentPlaying,
            onClick = {},
        )
        SongRow(
            content = sample.copy(title = AnnotatedString("歌曲选择器 · 未选中")),
            selection = SongRowSelection.Picker(false),
            onClick = {},
        )
        SongRow(
            content = sample.copy(title = AnnotatedString("歌曲选择器 · 已选中")),
            selection = SongRowSelection.Picker(true),
            onClick = {},
        )
        SongRow(
            content =
                sample.copy(
                    title = AnnotatedString("已在歌单 · 禁用"),
                    subtitle = AnnotatedString("示例艺人 · 已在歌单"),
                ),
            selection = SongRowSelection.Picker(true),
            enabled = false,
            onClick = {},
        )
        HorizontalDivider()
        SongRow(
            content = sample.copy(title = AnnotatedString("专辑曲目 · 保留序号")),
            leadingContent = { SongRowTrackNumber("07") },
            onClick = {},
            trailingContent = { SongRowMoreButton(onClick = {}) },
        )
        SongRow(
            content =
                sample.copy(
                    title = AnnotatedString("榜单歌曲"),
                    subtitle = AnnotatedString("示例艺人 · 播放 128 次"),
                ),
            leadingContent = { SongRowRankArtwork(rank = 1, artwork = null) },
            onClick = {},
            trailingContent = { SongRowMoreButton(onClick = {}) },
        )
        SongRow(
            content = sample.copy(title = AnnotatedString("队列歌曲 · 拖动把手")),
            onClick = {},
            onLongClick = {},
            trailingContent = { SongRowDragHandle() },
        )
        SongRow(
            content = sample.copy(title = AnnotatedString("已忽略歌曲 · 恢复")),
            onClick = {},
            trailingContent = { SongRowRestoreButton(onClick = {}) },
        )
    }
}

@Preview(name = "搜索高亮 · 320dp", widthDp = 320, showBackground = true)
@Composable
private fun SongRowSearchPreview() {
    SongRowPreviewTheme {
        val title =
            buildAnnotatedString {
                append("这是一首")
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                    append("夜航")
                }
                append("主题的超长歌曲名称，用来验证单行省略")
            }
        SongRow(
            content =
                SongRowContent(
                    title = title,
                    subtitle = AnnotatedString("名称很长的艺人 · 名称很长的专辑"),
                    durationText = "123:45",
                ),
            onClick = {},
            subtitleLeadingContent = {
                Text("Hi-Res", style = MaterialTheme.typography.labelSmall)
            },
            trailingContent = { SongRowMoreButton(onClick = {}) },
        )
    }
}

@Preview(name = "独立专辑列 · 840dp", widthDp = 840, showBackground = true)
@Composable
private fun SongRowAlbumColumnPreview() {
    SongRowPreviewTheme {
        SongRow(
            content =
                SongRowContent(
                    title = AnnotatedString("夜航星"),
                    subtitle = AnnotatedString("示例艺人"),
                    durationText = "4:28",
                    albumText = "这是宽容器中的独立专辑列",
                ),
            playback = SongRowPlayback.CurrentPaused,
            onClick = {},
            trailingContent = { SongRowMoreButton(onClick = {}) },
        )
    }
}

@Composable
private fun SongRowPreviewTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, content = content)
    }
}
