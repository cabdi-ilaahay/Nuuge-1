package com.xamse.nuge.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val NugeColors = darkColorScheme(
    primary = Color(0xFF7BE0A8),
    onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF14543A),
    onPrimaryContainer = Color(0xFFCFF7DF),
    secondaryContainer = Color(0xFF1D4A35),
    background = Color(0xFF0B1F16),
    surface = Color(0xFF0B1F16),
    surfaceVariant = Color(0xFF17352A),
    surfaceContainerHighest = Color(0xFF17352A),
    surfaceContainerHigh = Color(0xFF143025),
    error = Color(0xFFFFB4A9)
)

fun money(v: Long) = "%,d".format(Locale.US, v)
fun usd(cents: Long) = "$%,.2f".format(Locale.US, cents / 100.0)
fun time(ms: Long): String = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(ms))

@Composable
fun Empty(text: String) = Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
    Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.outline)
}

@Composable
fun Section(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
fun Stat(label: String, value: String) = Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
    Text(label, Modifier.weight(1f))
    Text(value, fontWeight = FontWeight.SemiBold)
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
