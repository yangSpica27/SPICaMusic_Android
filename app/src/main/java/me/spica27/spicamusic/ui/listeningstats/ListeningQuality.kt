package me.spica27.spicamusic.ui.listeningstats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.getQualityType
import me.spica27.spicamusic.common.entity.isLossless
import me.spica27.spicamusic.storage.api.ListeningStats
import me.spica27.spicamusic.ui.theme.Shapes
import me.spica27.spicamusic.ui.theme.Spacing
import java.text.NumberFormat

internal data class ListeningSpec(
    val sampleRate: Int,
    val bitDepth: Int,
)

internal data class ListeningQualityData(
    val total: Long,
    val lossless: Long,
    val hiRes: Long,
    val codecs: Map<String, Long>,
    val specs: Map<ListeningSpec, Long>,
    val estimated: Boolean,
    val hasIncompleteSpecs: Boolean,
)

internal fun ListeningStats.toQualityData(): ListeningQualityData {
    val lossless = formats.filter { it.format.getQualityType().isLossless() }
    val codecs = formats.groupingBy { it.format.codec }.fold(0L) { sum, item -> sum + item.playedDuration }.toMutableMap()
    val missingDuration = (totals.totalPlayedDuration - formats.sumOf { it.playedDuration }).coerceAtLeast(0L)
    if (missingDuration > 0L) codecs[""] = (codecs[""] ?: 0L) + missingDuration
    val specs =
        lossless
            .filter { it.format.sampleRate > 0 && it.format.bitDepth > 0 }
            .groupingBy { ListeningSpec(it.format.sampleRate, it.format.bitDepth) }
            .fold(0L) { sum, item -> sum + item.playedDuration }
    return ListeningQualityData(
        total = totals.totalPlayedDuration,
        lossless = lossless.sumOf { it.playedDuration },
        hiRes = lossless.filter { it.format.bitDepth >= 24 && it.format.sampleRate >= 48_000 }.sumOf { it.playedDuration },
        codecs = codecs.entries.sortedWith(compareBy({ it.key.isEmpty() }, { -it.value }, { it.key })).associate { it.toPair() },
        specs = specs,
        estimated = formats.any { it.estimated && it.format.codec.isNotEmpty() },
        hasIncompleteSpecs = lossless.any { it.format.sampleRate <= 0 || it.format.bitDepth <= 0 },
    )
}

@Composable
internal fun ListeningQuality(
    stats: ListeningStats,
    modifier: Modifier = Modifier,
) {
    val quality = remember(stats) { stats.toQualityData() }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.Medium)) {
        StatsCard {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Large), modifier = Modifier.fillMaxWidth()) {
                StatsMetric(
                    share(quality.lossless, quality.total),
                    stringResource(R.string.listening_stats_lossless_share),
                    Modifier.weight(1f),
                )
                StatsMetric(share(quality.hiRes, quality.total), stringResource(R.string.listening_stats_hi_res_share), Modifier.weight(1f))
            }
            if (quality.total > 0) CodecDistribution(quality)
        }
        SpecsCard(quality)
    }
}

@Composable
private fun CodecDistribution(quality: ListeningQualityData) {
    val colors = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val palette =
        listOf(colors.primary, colors.tertiary, colors.secondary, colors.primary.copy(alpha = 0.52f), colors.tertiary.copy(alpha = 0.52f))
    var knownCount = 0
    val segments =
        quality.codecs.map { (codec, duration) ->
            val tint = if (codec.isEmpty()) colors.outlineVariant else palette[knownCount++ % palette.size]
            CodecSegment(codec, duration, tint)
        }
    Canvas(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(20.dp)
                .clip(Shapes.SmallCornerBasedShape),
    ) {
        var offset = 0f
        segments.forEach { segment ->
            val width = size.width * (segment.duration.toDouble() / quality.total).toFloat()
            val left = if (rtl) size.width - offset - width else offset
            drawRect(segment.color, Offset(left, 0f), Size(width, size.height))
            offset += width
        }
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
        verticalArrangement = Arrangement.spacedBy(Spacing.Small),
    ) {
        segments.forEach { segment ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(segment.color, CircleShape))
                val label = segment.codec.ifEmpty { stringResource(R.string.listening_stats_unknown_format) }
                Text("$label ${share(segment.duration, quality.total)}", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    val knownDuration = quality.total - (quality.codecs[""] ?: 0L)
    QualityNote(stringResource(R.string.listening_stats_format_coverage, share(knownDuration, quality.total)))
    if (quality.estimated) QualityNote(stringResource(R.string.listening_stats_estimated_format))
}

private data class CodecSegment(
    val codec: String,
    val duration: Long,
    val color: Color,
)

@Composable
private fun SpecsCard(quality: ListeningQualityData) {
    val colors = MaterialTheme.colorScheme
    StatsCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Small)) {
            StatsCardTitle(R.string.listening_stats_specs, Modifier.weight(1f))
            if (quality.specs.isNotEmpty()) QualityNote("kHz")
        }
        if (quality.specs.isEmpty()) {
            QualityNote(stringResource(R.string.listening_stats_specs_unavailable))
        } else {
            val specDurations = quality.specs
            val sampleRates =
                remember(specDurations) {
                    specDurations.keys
                        .map { it.sampleRate }
                        .distinct()
                        .sorted()
                }
            val bitDepths =
                remember(specDurations) {
                    specDurations.keys
                        .map { it.bitDepth }
                        .distinct()
                        .sorted()
                }
            val maxDuration = remember(specDurations) { specDurations.values.max() }
            var selection by remember { mutableStateOf<ListeningSpec?>(null) }
            val selected = selection?.takeIf { it in specDurations }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val labelWidth = 60.dp
                val cellWidth = ((maxWidth - labelWidth - Spacing.ExtraSmall * sampleRates.size) / sampleRates.size).coerceAtLeast(52.dp)
                Column(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)) {
                        Box(Modifier.width(labelWidth))
                        sampleRates.forEach { sampleRate ->
                            Text(
                                text = formatSampleRate(sampleRate),
                                modifier = Modifier.width(cellWidth),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    bitDepths.forEach { bitDepth ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.listening_stats_bit_depth, bitDepth),
                                modifier = Modifier.width(labelWidth),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            sampleRates.forEach { sampleRate ->
                                val spec = ListeningSpec(sampleRate, bitDepth)
                                val duration = specDurations[spec]
                                val value = duration?.let { share(it, quality.total) }.orEmpty()
                                val isSelected = selected == spec
                                val cellModifier = Modifier.width(cellWidth).heightIn(min = 48.dp).clip(Shapes.SmallCornerBasedShape)
                                if (duration == null) {
                                    Box(cellModifier.background(colors.surfaceContainerHighest))
                                } else {
                                    val description = specDetails(spec, duration, quality.total)
                                    val strength = (duration.toDouble() / maxDuration).toFloat()
                                    val background =
                                        if (isSelected) {
                                            colors.primary
                                        } else {
                                            lerp(
                                                colors.surfaceContainer,
                                                colors.primaryContainer,
                                                0.25f + 0.75f * strength,
                                            )
                                        }
                                    Box(
                                        modifier =
                                            cellModifier
                                                .background(background)
                                                .selectable(isSelected, role = Role.Button, onClick = {
                                                    selection =
                                                        if (isSelected) null else spec
                                                })
                                                .semantics { contentDescription = description }
                                                .padding(vertical = Spacing.Small, horizontal = Spacing.ExtraSmall),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            value,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isSelected) colors.onPrimary else colors.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val activeSpec = selected
            QualityNote(
                if (activeSpec != null) {
                    specDetails(activeSpec, specDurations.getValue(activeSpec), quality.total)
                } else {
                    stringResource(R.string.listening_stats_share_of_duration)
                },
            )
        }
        if (quality.hasIncompleteSpecs) QualityNote(stringResource(R.string.listening_stats_incomplete_specs))
    }
}

@Composable
private fun specDetails(
    spec: ListeningSpec,
    duration: Long,
    total: Long,
): String =
    stringResource(
        R.string.listening_stats_spec_details,
        formatSampleRate(spec.sampleRate),
        spec.bitDepth,
        formatListeningDuration(duration),
        share(duration, total),
    )

@Composable
private fun formatSampleRate(sampleRate: Int): String =
    NumberFormat.getNumberInstance(listeningLocale()).apply { maximumFractionDigits = 3 }.format(sampleRate / 1_000.0)

@Composable
private fun share(
    duration: Long,
    total: Long,
): String {
    if (total <= 0L) return "—"
    val ratio = (duration.toDouble() / total).coerceIn(0.0, 1.0)
    val percentage = NumberFormat.getPercentInstance(listeningLocale())
    return if (ratio > 0.0 && ratio < 0.005) "<${percentage.format(0.01)}" else percentage.format(ratio)
}

@Composable
private fun QualityNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
