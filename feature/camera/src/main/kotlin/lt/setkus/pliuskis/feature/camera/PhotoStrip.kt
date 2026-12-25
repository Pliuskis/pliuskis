package lt.setkus.pliuskis.feature.camera

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.theme.Spacing

private val ThumbnailSize = 64.dp
private val ThumbnailCorner = 12.dp
private val RemoveBadgeSize = 24.dp
private val RemoveIconSize = 16.dp
private val RemoveOffset = 14.dp
private val DashLength = 6.dp
private val DashStroke = 1.5.dp
private const val THUMBNAIL_MIN_PIXELS = 256

@Composable
internal fun PhotoStrip(
    photos: List<ByteArray>,
    capacity: Int,
    onRemovePhoto: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.padding(top = Spacing.xs, end = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        repeat(capacity) { index ->
            val photo = photos.getOrNull(index)
            if (photo == null) {
                EmptySlot()
            } else {
                Thumbnail(photo = photo, position = index + 1, onRemove = onRemovePhoto)
            }
        }
        Spacer(modifier = Modifier.width(Spacing.xxs))
        Text(
            text = stringResource(R.string.camera_photo_counter, photos.size, capacity),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Thumbnail(
    photo: ByteArray,
    position: Int,
    onRemove: (Int) -> Unit,
) {
    val bitmap = remember(photo) { decodeThumbnail(photo) }
    Box(modifier = Modifier.size(ThumbnailSize)) {
        Box(
            modifier =
                Modifier
                    .size(ThumbnailSize)
                    .clip(RoundedCornerShape(ThumbnailCorner))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(ThumbnailSize),
                )
            }
        }
        IconButton(
            onClick = { onRemove(position) },
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = RemoveOffset, y = -RemoveOffset),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(RemoveBadgeSize)
                        .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.camera_remove_photo, position),
                    tint = Color.Black,
                    modifier = Modifier.size(RemoveIconSize),
                )
            }
        }
    }
}

@Composable
private fun EmptySlot() {
    val color = MaterialTheme.colorScheme.outline
    Box(
        modifier =
            Modifier
                .size(ThumbnailSize)
                .drawBehind {
                    val dash = DashLength.toPx()
                    val dashes = PathEffect.dashPathEffect(floatArrayOf(dash, dash))
                    val outline = Stroke(width = DashStroke.toPx(), pathEffect = dashes)
                    drawRoundRect(color = color, cornerRadius = CornerRadius(ThumbnailCorner.toPx()), style = outline)
                },
    )
}

private fun decodeThumbnail(photo: ByteArray): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(photo, 0, photo.size, bounds)
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(minOf(bounds.outWidth, bounds.outHeight)) }
    return BitmapFactory.decodeByteArray(photo, 0, photo.size, options)?.asImageBitmap()
}

private fun sampleSize(shortSide: Int): Int {
    var sample = 1
    while (shortSide / (sample * 2) >= THUMBNAIL_MIN_PIXELS) {
        sample *= 2
    }
    return sample
}
