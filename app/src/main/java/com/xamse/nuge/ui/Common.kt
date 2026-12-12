package com.xamse.nuge.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val NugeColors = darkColorScheme(
    primary = Color(0xFF5CE1A0),
    onPrimary = Color(0xFF003822),
    primaryContainer = Color(0xFF0F5C3F),
    onPrimaryContainer = Color(0xFFCFF7DF),
    secondary = Color(0xFF9ED9BC),
    secondaryContainer = Color(0xFF1D4A35),
    tertiary = Color(0xFFFFC857),
    onTertiary = Color(0xFF3B2A00),
    tertiaryContainer = Color(0xFF5A4300),
    onTertiaryContainer = Color(0xFFFFE9B0),
    background = Color(0xFF071A14),
    onBackground = Color(0xFFE4F2EA),
    surface = Color(0xFF071A14),
    onSurface = Color(0xFFE4F2EA),
    surfaceVariant = Color(0xFF17352A),
    onSurfaceVariant = Color(0xFFA3BFB1),
    surfaceContainer = Color(0xFF0E271D),
    surfaceContainerHigh = Color(0xFF123125),
    surfaceContainerHighest = Color(0xFF1A4032),
    outline = Color(0xFF4F7565),
    outlineVariant = Color(0xFF244A3B),
    error = Color(0xFFFFB4A9)
)

val NugeShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp)
)

/** Gradient-yada guud ee app-ka. */
val HeroBrush = Brush.linearGradient(listOf(Color(0xFF14805A), Color(0xFF0B3F2D), Color(0xFF082A1F)))
val GoldBrush = Brush.linearGradient(listOf(Color(0xFFFFD36E), Color(0xFFE5A52B)))
val GreenBrush = Brush.linearGradient(listOf(Color(0xFF6BEBB0), Color(0xFF2FBF82)))

fun money(v: Long) = "%,d".format(Locale.US, v)
fun usd(cents: Long) = "$%,.2f".format(Locale.US, cents / 100.0)
fun time(ms: Long): String = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(ms))

@Composable
fun Empty(text: String) = Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
    Text(
        text,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
fun Section(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier.fillMaxWidth().padding(vertical = 6.dp),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
fun Stat(label: String, value: String) = Row(
    Modifier.fillMaxWidth().padding(vertical = 3.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, fontWeight = FontWeight.SemiBold)
}

enum class PillTone { Good, Warn, Bad, Neutral }

@Composable
fun Pill(text: String, tone: PillTone = PillTone.Neutral) {
    val color = when (tone) {
        PillTone.Good -> Color(0xFF7BE0A8)
        PillTone.Warn -> Color(0xFFFFD27A)
        PillTone.Bad -> Color(0xFFFFB4A9)
        PillTone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.16f)) {
        Text(
            text,
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(18.dp),
        colors = if (danger) {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        } else ButtonDefaults.buttonColors()
    ) { Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun Confirm(title: String, text: String, yes: String, onYes: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onDismiss(); onYes() }) { Text(yes) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Maya") } }
    )
}


/** Kaarka weyn ee gradient-ka leh (Subscription, Admin header). */
@Composable
fun HeroCard(modifier: Modifier = Modifier, brush: Brush = HeroBrush, content: @Composable () -> Unit) {
    Box(
        modifier.fillMaxWidth()
            .background(brush, RoundedCornerShape(28.dp))
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

/** Badge goobaaban oo icon ama emoji leh. */
@Composable
fun IconBadge(text: String, modifier: Modifier = Modifier, size: Int = 52) {
    Box(
        modifier.size(size.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        Alignment.Center
    ) { Text(text, fontSize = (size * 0.42f).sp) }
}

/** Fariin muuqata ah oo midab leh (digniin, guul, khalad). */
@Composable
fun Banner(text: String, tone: PillTone = PillTone.Neutral, modifier: Modifier = Modifier) {
    val color = when (tone) {
        PillTone.Good -> Color(0xFF7BE0A8)
        PillTone.Warn -> Color(0xFFFFD27A)
        PillTone.Bad -> Color(0xFFFFB4A9)
        PillTone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = color.copy(alpha = 0.14f)) {
        Text(text, Modifier.padding(14.dp), color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) { Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun Gap(h: Int = 8) = Spacer(Modifier.height(h.dp))
