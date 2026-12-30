package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToLong

@Composable
fun rememberAnimatedLong(
    targetValue: Long,
    durationMillis: Int = 750,
    delayMillis: Int = 0,
): Long {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(targetValue) {
        if (delayMillis > 0) delay(delayMillis.toLong())
        anim.animateTo(
            targetValue = targetValue.toFloat(),
            animationSpec = tween(
                durationMillis = durationMillis,
                easing = FastOutSlowInEasing
            )
        )
    }
    return anim.value.toDouble().roundToLong()
}

@Composable
fun AnimatedRupiahText(
    amount: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    prefix: String = "",
    durationMillis: Int = 750,
) {
    val displayed = rememberAnimatedLong(targetValue = amount, durationMillis = durationMillis)
    Text(
        text = prefix + formatRupiah(displayed),
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = overflow,
    )
}

@Composable
fun AnimatedCountText(
    count: Int,
    modifier: Modifier = Modifier,
    suffix: String = "",
    prefix: String = "",
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    durationMillis: Int = 650,
) {
    val displayed = rememberAnimatedLong(targetValue = count.toLong(), durationMillis = durationMillis)
    Text(
        text = "$prefix$displayed$suffix",
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = overflow,
    )
}

fun Modifier.scrollReveal(
    index: Int = 0,
    maxStagger: Int = 6,
    offsetY: Dp = 20.dp,
    durationMillis: Int = 380,
): Modifier = composed {
    val progress = remember { Animatable(0f) }
    val offsetPx = with(LocalDensity.current) { offsetY.toPx() }
    LaunchedEffect(Unit) {
        val staggerMs = (index.coerceIn(0, maxStagger) * 45).toLong()
        if (staggerMs > 0L) delay(staggerMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMillis,
                easing = FastOutSlowInEasing
            )
        )
    }
    graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * offsetPx
    }
}
