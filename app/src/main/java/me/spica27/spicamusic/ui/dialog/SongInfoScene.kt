package me.spica27.spicamusic.ui.dialog

import android.content.ClipData
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.ui.component.DialogContainer
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.player.formatTime
import me.spica27.spicamusic.ui.theme.Shapes
import me.spica27.spicamusic.ui.widget.AudioCover
import java.util.Locale

@Composable
fun SongInfoDialogContent(song: Song) {
    val backStack = LocalBackStack.current
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copySuccess = stringResource(R.string.copy_success)
    val fileSize = Formatter.formatFileSize(context, song.size)
    val onCopy: (InfoField) -> Unit = { field ->
        scope.launch {
            clipboard.setClipEntry(ClipData.newPlainText(field.label, field.value).toClipEntry())
            Toast.makeText(context, copySuccess, Toast.LENGTH_SHORT).show()
        }
    }

    DialogContainer(
        modifier = Modifier.systemBarsPadding(),
        enableElasticDrag = false,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            DetailDialogHeader(
                title = stringResource(R.string.song_info_dialog_title),
                subtitle = song.displayName,
                onClose = { backStack.removeLastOrNull() },
                leading = {
                    AudioCover(
                        artwork = song.artwork(),
                        modifier = Modifier.size(52.dp).clip(Shapes.MediumCornerBasedShape),
                    )
                },
            )
            Column(
                modifier =
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                InfoSection(
                    title = stringResource(R.string.song_details),
                    fields = songDetailsFields(song),
                    onCopy = onCopy,
                )
                InfoSection(
                    title = stringResource(R.string.file_details),
                    fields =
                        listOf(
                            InfoField(stringResource(R.string.info_file_path), song.path, multiline = true),
                            InfoField(stringResource(R.string.info_file_size), fileSize),
                            InfoField(stringResource(R.string.info_file_format), song.codec.ifBlank { song.mimeType }),
                        ),
                    onCopy = onCopy,
                )
                val audioFields = audioInfoFields(song)
                if (audioFields.isNotEmpty()) {
                    InfoSection(
                        title = stringResource(R.string.audio_info),
                        fields = audioFields,
                        onCopy = onCopy,
                    )
                }
            }
        }
    }
}

private data class InfoField(
    val label: String,
    val value: String,
    val multiline: Boolean = false,
)

@Composable
private fun songDetailsFields(song: Song): List<InfoField> =
    buildList {
        add(InfoField(stringResource(R.string.song_displayname), song.displayName))
        add(InfoField(stringResource(R.string.song_artist), song.artist.ifBlank { stringResource(R.string.unknown_artist) }))
        add(InfoField(stringResource(R.string.song_album), song.album))
        val trackPosition =
            listOfNotNull(
                song.discNumber.takeIf { it > 0 }?.let { stringResource(R.string.song_disc_format, it) },
                song.trackNumber.takeIf { it > 0 }?.let { stringResource(R.string.song_track_format, it) },
            ).joinToString(" · ")
        if (trackPosition.isNotEmpty()) {
            add(InfoField(stringResource(R.string.song_track_position), trackPosition))
        }
        if (song.year > 0) {
            add(InfoField(stringResource(R.string.song_year), song.year.toString()))
        }
        if (song.composer.isNotBlank()) {
            add(InfoField(stringResource(R.string.artist_role_composer), song.composer))
        }
        if (song.lyricist.isNotBlank()) {
            add(InfoField(stringResource(R.string.artist_role_lyricist), song.lyricist))
        }
        add(InfoField(stringResource(R.string.song_duration), formatTime(song.duration)))
    }

@Composable
private fun audioInfoFields(song: Song): List<InfoField> =
    buildList {
        if (song.sampleRate > 0) {
            add(
                InfoField(
                    stringResource(R.string.sample_rate_label),
                    stringResource(R.string.sample_rate_format, formatSampleRate(song.sampleRate)),
                ),
            )
        }
        if (song.bitRate > 0) {
            add(InfoField(stringResource(R.string.bitrate_label), stringResource(R.string.kbps_format, song.bitRate / 1000)))
        }
        if (song.channels > 0) {
            val channels =
                if (song.channels == 1) stringResource(R.string.mono) else stringResource(R.string.channels_format, song.channels)
            add(InfoField(stringResource(R.string.channel_count_label), channels))
        }
        if (song.digit > 0) {
            add(InfoField(stringResource(R.string.bit_depth_label), stringResource(R.string.bit_depth_format, song.digit)))
        }
    }

@Composable
private fun InfoSection(
    title: String,
    fields: List<InfoField>,
    onCopy: (InfoField) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            modifier = Modifier.padding(start = 14.dp).semantics { heading() },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DetailDialogGroup {
            fields.forEachIndexed { index, field ->
                if (index > 0) DetailDialogDivider(startInset = 14.dp)
                InfoRow(field = field, onCopy = { onCopy(field) })
            }
        }
    }
}

@Composable
private fun InfoRow(
    field: InfoField,
    onCopy: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 14.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (field.multiline) {
            Column(
                modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(text = field.label, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = field.value,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Text(
                text = field.label,
                modifier = Modifier.weight(0.42f).padding(end = 8.dp, top = 8.dp, bottom = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = field.value,
                modifier = Modifier.weight(0.58f).padding(vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onCopy, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = stringResource(R.string.copy_field_format, field.label),
                modifier = Modifier.size(17.dp),
                tint = colors.onSurfaceVariant,
            )
        }
    }
}

private fun formatSampleRate(sampleRate: Int): String =
    if (sampleRate % 1000 == 0) {
        (sampleRate / 1000).toString()
    } else {
        String.format(Locale.getDefault(), "%.1f", sampleRate / 1000f)
    }
