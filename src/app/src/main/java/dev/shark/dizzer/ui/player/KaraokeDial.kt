package dev.shark.dizzer.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.fill.MicrophoneStage
import com.adamglin.phosphoricons.regular.MicrophoneStage as MicrophoneStageOutline
import dev.shark.dizzer.R
import dev.shark.dizzer.ui.glass.LocalGlassEffectConfig
import dev.shark.dizzer.ui.glass.backdrop.Backdrop
import dev.shark.dizzer.ui.glass.liquidGlass

/** Initial level used when the listener activates vocal reduction from the player shortcut. */
internal const val KARAOKE_DEFAULT_AMOUNT = 0.65f

/**
 * A persistent, explicit vocal-reduction control.
 *
 * The old thumb-sized microphone auto-closed after a couple of seconds and
 * offered no percentage or explanation. This card stays visible, states what
 * it is doing, and gives the listener both an on/off switch and a level slider.
 */
@Composable
fun KaraokeDial(
    amount: Float,
    onChange: (Float) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val level = amount.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    val active = level > 0f
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = modifier
            .width(216.dp)
            .clip(shape)
            .liquidGlass(
                config = LocalGlassEffectConfig.current,
                shape = shape,
                ownBackdrop = backdrop,
                highlightAlpha = BarHighlightAlpha,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (active) PhosphorIcons.Fill.MicrophoneStage
                    else MicrophoneStageOutline,
                contentDescription = stringResource(R.string.karaoke),
                tint = if (enabled) GlassInk else GlassInkDim,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp),
            ) {
                Text(
                    stringResource(R.string.karaoke),
                    style = MaterialTheme.typography.labelLarge,
                    color = GlassInk,
                )
                Text(
                    text = if (enabled) {
                        if (active) stringResource(
                            R.string.karaoke_on,
                            (level * 100f).toInt(),
                        ) else stringResource(R.string.karaoke_off)
                    } else {
                        stringResource(R.string.karaoke_unavailable)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = GlassInkDim,
                )
            }
            Switch(
                checked = active,
                enabled = enabled,
                onCheckedChange = { checked ->
                    onChange(if (checked) KARAOKE_DEFAULT_AMOUNT else 0f)
                },
            )
        }

        Slider(
            value = level,
            onValueChange = onChange,
            enabled = enabled,
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = if (enabled) stringResource(R.string.karaoke_description)
                else stringResource(R.string.karaoke_unavailable_detail),
            style = MaterialTheme.typography.labelSmall,
            color = GlassInkDim,
        )
    }
}
