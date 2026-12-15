package dev.shark.dizzer.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.shark.dizzer.R
import dev.shark.dizzer.ui.theme.Ink

/**
 * The app name in the header.
 *
 * This used to be rendered as a six-by-ten grid of thick, square-ended
 * polylines. Compose's text renderer gives the same high-quality antialiasing
 * as the rest of the interface and scales cleanly on every density.
 */
@Composable
fun DizzerWordmark(
    height: Dp,
    modifier: Modifier = Modifier,
    color: Color = Ink,
) {
    val fontSize = with(LocalDensity.current) { height.toSp() }
    Text(
        text = "DIZZER",
        color = color,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = fontSize,
        lineHeight = fontSize,
        letterSpacing = 0.035.em,
        maxLines = 1,
        modifier = modifier.heightIn(min = height),
    )
}

@Composable
fun AppLockup(
    modifier: Modifier = Modifier,
    iconSize: Dp = 28.dp,
    nameHeight: Dp = 14.dp,
    plate: dev.shark.dizzer.ui.glass.backdrop.Backdrop? = null,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (plate == null) {
            AppGlyph(iconSize)
        } else {
            AppPlate(iconSize, plate)
        }
        Spacer(Modifier.width(iconSize * 0.32f))
        DizzerWordmark(nameHeight)
    }
}

/**
 * A round glass plate with a round-cropped version of the artwork.
 *
 * The launcher source is square and has black padding around the artwork.
 * Drawing that square, small, on a circular glass pane made it look like a
 * broken miniature launcher tile. Crop it to the pane instead: the artwork
 * fills the round mark and the square tile edges can no longer show through.
 */
@Composable
fun AppPlate(
    size: Dp,
    backdrop: dev.shark.dizzer.ui.glass.backdrop.Backdrop,
    modifier: Modifier = Modifier,
) {
    val accent = androidx.compose.material3.MaterialTheme.colorScheme.primary
    dev.shark.dizzer.ui.glass.LiquidButton(
        onClick = {},
        backdrop = backdrop,
        isInteractive = false,
        modifier = modifier.size(size),
        contentHeight = size,
        contentPadding = 0.dp,
    ) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                drawCircle(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        0f to accent.copy(alpha = 0.34f),
                        1f to accent.copy(alpha = 0f),
                        start = androidx.compose.ui.geometry.Offset.Zero,
                        end = androidx.compose.ui.geometry.Offset(this.size.width, this.size.height),
                    ),
                )
            }
            AppGlyph(
                size = size * 0.84f,
                modifier = Modifier.clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/** The launcher artwork, optionally cropped to a shape for in-app use. */
@Composable
fun AppGlyph(
    size: Dp,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
) {
    Image(
        painter = painterResource(R.drawable.ic_app_mark),
        contentDescription = null,
        contentScale = contentScale,
        modifier = modifier.size(size),
    )
}
