package dev.shark.dizzer.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.Regular
import com.adamglin.phosphoricons.fill.MicrophoneStage
import com.adamglin.phosphoricons.regular.MicrophoneStage as MicrophoneStageRegular
import dev.shark.dizzer.R
import dev.shark.dizzer.ui.glass.LocalGlassEffectConfig
import dev.shark.dizzer.ui.glass.backdrop.Backdrop
import dev.shark.dizzer.ui.glass.liquidGlass

/** Level applied when vocal reduction is switched on from a shortcut. */
internal const val KARAOKE_DEFAULT_AMOUNT = 0.65f

/**
 * How much of the singing to take away.
 *
 * A persistent card, and deliberately not the thumb-sized auto-closing dial
 * this replaced. That one had to be found, dragged in the right direction
 * before it closed itself again two seconds later, and a plain tap — the one
 * gesture everybody tries first — only opened it without changing the sound,
 * so the microphone looked broken while nothing had failed but the control.
 * This stays where it is put, says in words what it is doing and at how much,
 * and both the switch and the slider write the setting directly.
 *
 * [expandSignal] is kept from the dial's signature: the badge over the cover
 * bumps it when it sends the listener here. The card no longer has a closed
 * state to expand into, so the signal is accepted and ignored — the badge
 * itself now applies the default level, which is what the tap was asking for.
 */
@Composable
fun KaraokeDial(
    amount: Float,
    onChange: (Float) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    expandSignal: Int = 0,
) {
    val level = amount.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    val active = level > 0f
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = modifier
            .width(204.dp)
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
                    else PhosphorIcons.Regular.MicrophoneStageRegular,
                contentDescription = stringResource(R.string.karaoke),
                tint = GlassInk,
                modifier = Modifier.size(20.dp),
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
                    text = if (active) {
                        stringResource(R.string.karaoke_on, (level * 100f).toInt())
                    } else {
                        stringResource(R.string.karaoke_off)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = GlassInkDim,
                )
            }
            Switch(
                checked = active,
                onCheckedChange = { checked ->
                    onChange(if (checked) KARAOKE_DEFAULT_AMOUNT else 0f)
                },
            )
        }

        Slider(
            value = level,
            onValueChange = { value ->
                // Off is a place you have to mean: without the step, easing
                // towards quiet turned the effect off altogether.
                onChange(if (value < OFF_BELOW) 0f else value.coerceIn(0f, 1f))
            },
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = stringResource(R.string.karaoke_description),
            style = MaterialTheme.typography.labelSmall,
            color = GlassInkDim,
        )
    }
}

/** Under this there is nothing left to hear, so it reads as off. */
private const val OFF_BELOW = 0.04f
