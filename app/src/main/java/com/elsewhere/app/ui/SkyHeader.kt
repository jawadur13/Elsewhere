package com.elsewhere.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.elsewhere.app.core.SkyPhase

/** The last letter has gone elsewhere. */
@Composable
fun Wordmark(size: TextUnit, color: Color, modifier: Modifier = Modifier) = Text(
    buildAnnotatedString {
        append("elsewher")
        withStyle(SpanStyle(baselineShift = BaselineShift(0.3f))) { append("e") }
    },
    modifier,
    style = TextStyle(
        fontFamily = Gabarito, fontWeight = FontWeight.Bold, fontSize = size, color = color, letterSpacing = (-0.02).em,
    ),
    maxLines = 1,
)

// Horizontal and vertical position as a share of the sky, then radius in dp.
private val STARS = listOf(
    Triple(.15f, .51f, 1.8f), Triple(.31f, .73f, 1.4f), Triple(.50f, .45f, 1.6f), Triple(.89f, .43f, 1.5f),
    Triple(.22f, .92f, 1.3f), Triple(.93f, .88f, 1.7f), Triple(.46f, .84f, 1.2f), Triple(.07f, .80f, 1.2f),
)

/** The upper sky: two bands, the sun or moon at its real height, the logo, and the session status. */
@Composable
fun SkyHeader(phase: SkyPhase, sunElevation: Double, status: String, running: Boolean, modifier: Modifier = Modifier) {
    val sky = LocalSky.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // A short sky has no room under the logo row, so the disc sits behind the band below instead.
        val short = maxHeight < 220.dp
        val lowest = maxHeight - if (short) 12.dp else 56.dp
        val highest = if (short) lowest else 150.dp
        val discY by animateDpAsState(
            when (phase) {
                SkyPhase.DAY -> lerp(lowest, highest, (sunElevation / 60).coerceIn(0.0, 1.0).toFloat())
                SkyPhase.DUSK -> maxHeight - 4.dp // half behind the band below
                SkyPhase.NIGHT -> lerp(lowest, highest, 0.6f)
            },
            tween(900), label = "disc",
        )
        val stars by animateFloatAsState(if (phase == SkyPhase.NIGHT && !short) 1f else 0f, tween(900), label = "stars")
        Canvas(Modifier.fillMaxSize()) {
            drawRect(sky.top)
            drawRect(sky.upper, Offset(0f, size.height * 0.5f), Size(size.width, size.height * 0.5f))
            STARS.forEach { (x, y, radius) ->
                drawCircle(sky.onTop, radius.dp.toPx(), Offset(size.width * x, size.height * y), alpha = stars)
            }
            drawCircle(sky.disc, 48.dp.toPx(), Offset(size.width - 100.dp.toPx(), discY.toPx()))
        }
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 12.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            Wordmark(28.sp, sky.onTop)
            val pill = if (running) {
                Modifier.background(sky.pill, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp)
            } else {
                Modifier
            }
            Text(status, pill, color = if (running) sky.onPill else sky.onTop, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** The band of sky that names the place. */
@Composable
fun PlaceBand(lead: String?, title: String, line: String, action: @Composable () -> Unit) {
    val sky = LocalSky.current
    val size = when {
        '\n' in title || title.length > 10 -> 36.dp
        title.length <= 6 -> 76.dp
        else -> 52.dp
    }
    // Sized in dp because it is already far larger than any text-size setting would make it.
    val titleSize = with(LocalDensity.current) { size.toSp() }
    Column(Modifier.fillMaxWidth().background(sky.middle).padding(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 22.dp)) {
        if (lead != null) Text(lead, color = sky.onSky, style = MaterialTheme.typography.bodyLarge)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Text(
                title, Modifier.weight(1f), sky.onSky,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = titleSize, lineHeight = titleSize * 1.05f),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            action()
        }
        Text(line, Modifier.padding(top = 6.dp), color = sky.onSky, style = MaterialTheme.typography.bodyLarge)
    }
}
