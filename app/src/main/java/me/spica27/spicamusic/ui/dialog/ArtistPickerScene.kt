package me.spica27.spicamusic.ui.dialog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.ArtistCredit
import me.spica27.spicamusic.common.entity.ArtistRole
import me.spica27.spicamusic.ui.component.DialogContainer
import me.spica27.spicamusic.ui.navigation.ArtistDetailRoute
import me.spica27.spicamusic.ui.navigation.ArtistPickerRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.Route
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.displayName

/** 只有一位艺人时直接进入详情页，多位署名时先选择；没有署名返回 null */
fun artistRouteFor(credits: List<ArtistCredit>): Route? =
    when (credits.distinctBy { it.artist.artistId }.size) {
        0 -> null
        1 -> ArtistDetailRoute(credits.first().artist)
        else -> ArtistPickerRoute(credits)
    }

@Composable
fun ArtistPickerDialogContent(credits: List<ArtistCredit>) {
    val backStack = LocalBackStack.current
    DialogContainer(
        modifier = Modifier.systemBarsPadding(),
        enableElasticDrag = false,
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
        ) {
            DetailDialogHeader(
                title = stringResource(R.string.choose_artist),
                subtitle = stringResource(R.string.choose_artist_subtitle),
                onClose = { backStack.removeLastOrNull() },
            )
            DetailDialogGroup(modifier = Modifier.heightIn(max = 360.dp)) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    credits.forEachIndexed { index, credit ->
                        if (index > 0) DetailDialogDivider(startInset = 64.dp)
                        ArtistCreditRow(
                            credit = credit,
                            onClick = {
                                backStack.removeLastOrNull()
                                backStack.add(ArtistDetailRoute(credit.artist))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistCreditRow(
    credit: ArtistCredit,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AudioCover(
            artwork = credit.artist.artwork(),
            modifier = Modifier.size(38.dp).clip(CircleShape),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = credit.artist.displayName(),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    stringResource(
                        when (credit.role) {
                            ArtistRole.ARTIST -> R.string.artist_role_artist
                            ArtistRole.COMPOSER -> R.string.artist_role_composer
                            ArtistRole.LYRICIST -> R.string.artist_role_lyricist
                        },
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
