package lt.setkus.pliuskis.feature.scan

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.scan.ConfidenceBand
import lt.setkus.pliuskis.core.scan.ScanCandidate

private val PlaceholderIconSize = 32.dp
private val ChipIconSize = 18.dp

@Composable
internal fun UserPhoto(
    photo: ByteArray,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(photo) { BitmapFactory.decodeByteArray(photo, 0, photo.size)?.asImageBitmap() }
    PhotoFrame(modifier = modifier) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
internal fun ReferencePhoto(
    url: String?,
    modifier: Modifier = Modifier,
) {
    val loads = url != null && !LocalInspectionMode.current
    PhotoFrame(modifier = modifier) {
        if (loads) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun PhotoFrame(
    modifier: Modifier,
    photo: @Composable () -> Unit,
) {
    Box(
        modifier =
            modifier
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = PliuskisIcons.Plant,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(PlaceholderIconSize),
        )
        photo()
    }
}

@Composable
internal fun CaptionedPhoto(
    caption: String,
    modifier: Modifier = Modifier,
    photo: @Composable (Modifier) -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        photo(Modifier.fillMaxWidth())
        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun BandChip(band: ConfidenceBand) {
    Row(
        modifier =
            Modifier
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                .padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
    ) {
        Icon(
            imageVector = PliuskisIcons.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(ChipIconSize),
        )
        Text(
            text = bandText(band),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
internal fun bandText(band: ConfidenceBand): String =
    stringResource(
        when (band) {
            ConfidenceBand.VERY_LIKELY -> R.string.scan_band_very_likely
            ConfidenceBand.PROBABLY -> R.string.scan_band_probably
            ConfidenceBand.NOT_SURE -> R.string.scan_band_not_sure
        },
    )

@Composable
internal fun typicalCaption(candidate: ScanCandidate): String =
    stringResource(R.string.scan_typical, candidate.commonName?.lowercase() ?: candidate.latinName)

@Composable
internal fun PhotoPair(
    userPhoto: ByteArray,
    candidate: ScanCandidate,
    aspectRatio: Float,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        CaptionedPhoto(caption = stringResource(R.string.scan_your_photo), modifier = Modifier.weight(1f)) {
            UserPhoto(photo = userPhoto, modifier = it.aspectRatio(aspectRatio))
        }
        CaptionedPhoto(caption = typicalCaption(candidate), modifier = Modifier.weight(1f)) {
            ReferencePhoto(url = candidate.referencePhotos.firstOrNull(), modifier = it.aspectRatio(aspectRatio))
        }
    }
}
