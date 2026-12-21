package com.polemarxos.doloma.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.polemarxos.doloma.R
import com.polemarxos.doloma.core.Outcome
import com.polemarxos.doloma.core.Score
import java.text.DateFormat
import java.util.Date

@Composable
fun SectionCard(title: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

/** The red "don't trust these ads" strip, on every screen that shows ads or results. */
@Composable
fun WarningBanner(modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), color = Bad, contentColor = Color.White, shape = RoundedCornerShape(12.dp)) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Warning, null)
            Text(stringResource(R.string.warn_short), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun Pill(text: String, color: Color, onColor: Color = Color.White) {
    Surface(color = color, contentColor = onColor, shape = RoundedCornerShape(50)) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun OutcomePill(o: Outcome) = when (o) {
    Outcome.BLOCKED -> Pill(stringResource(R.string.outcome_blocked), Good)
    Outcome.GOT_THROUGH -> Pill(stringResource(R.string.outcome_through), Bad)
    Outcome.SKIPPED -> Pill(stringResource(R.string.outcome_skipped), MaterialTheme.colorScheme.outline)
}

fun scoreColor(score: Int): Color = when (Score.grade(score)) {
    Score.Grade.EXCELLENT -> Good
    Score.Grade.GOOD -> Color(0xFF7DA83A)
    Score.Grade.FAIR -> Color(0xFFE08A00)
    Score.Grade.POOR -> Bad
}

@Composable
fun ScoreRing(score: Int, size: Dp, stroke: Dp = 10.dp) {
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val color = scoreColor(score)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val inset = w / 2
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(w))
            drawArc(color, -90f, 360f * score / 100f, false, topLeft, arcSize, style = Stroke(w, cap = StrokeCap.Round))
        }
        Text("$score", fontSize = (size.value * 0.32f).sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
fun dateTime(t: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(t))
}
