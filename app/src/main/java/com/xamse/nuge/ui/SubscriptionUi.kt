@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.xamse.nuge.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xamse.nuge.NugeApp
import com.xamse.nuge.phone.UssdReaderService
import com.xamse.nuge.sub.Cloud
import com.xamse.nuge.sub.PayState
import com.xamse.nuge.sub.PaySession
import com.xamse.nuge.sub.Plan
import com.xamse.nuge.sub.SubClock
import com.xamse.nuge.sub.fmtUsd
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Tiro-xiriirinta ID / PIN: sanduuq kasta hal lambar. */
@Composable
private fun DigitRow(code: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        code.forEach { ch ->
            Box(
                Modifier.weight(1f).height(66.dp)
                    .background(Color.Black.copy(alpha = 0.28f), RoundedCornerShape(16.dp)),
                Alignment.Center
            ) { Text(ch.toString(), fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color.White) }
        }
    }
}

/**
 * Marka hore: Google lama isticmaalo. Akoon cusub = hal taabasho (ID + PIN si toos ah ayaa loo sameeyaa),
 * akoon hore = ID + PIN. Admin: 7 jeer taabo summada Nuuge1.
 */
@Composable
fun AccountScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var stage by remember { mutableStateOf("welcome") }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var loginId by remember { mutableStateOf("") }
    var loginPin by remember { mutableStateOf("") }
    var adminPass by remember { mutableStateOf("") }
    var newId by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var taps by remember { mutableIntStateOf(0) }

    LaunchedEffect(stage) {
        if (stage != "creating") return@LaunchedEffect
        try {
            val r = Cloud.register(context)
            newId = r.first
            newPin = r.second
            msg = ""
            stage = "show"
        } catch (e: Exception) {
            msg = Cloud.errorText(e)
            stage = "welcome"
        }
    }

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF105A3F), Color(0xFF0A2B1F), Color(0xFF071A14)))
        )
    ) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Gap(16)
        Box(
            Modifier.size(150.dp).background(
                Brush.radialGradient(listOf(Color(0x665CE1A0), Color.Transparent)), CircleShape
            ),
            Alignment.Center
        ) {
            Box(
                Modifier.size(100.dp).background(GreenBrush, CircleShape).clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ) {
                    taps++
                    if (taps >= 7) { taps = 0; msg = ""; stage = "admin" }
                },
                Alignment.Center
            ) { Text("N", fontSize = 52.sp, fontWeight = FontWeight.Black, color = Color(0xFF00391F)) }
        }
        Text("Nuuge1", fontSize = 40.sp, fontWeight = FontWeight.Black, color = Color.White)
        Text(
            "Telesom ZAAD · Somtel eDahab",
            color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center, letterSpacing = 1.sp
        )
        Gap(10)

        when (stage) {
            "welcome" -> {
                Section("Ku soo dhawoow 👋") {
                    FeatureRow("⚡", "Degdeg ah", "Hal taabasho, waxba ma qorayso")
                    FeatureRow("🔒", "Ammaan", "ID iyo PIN 4-digit ah oo adiga kuu gaar ah")
                    FeatureRow("📱", "Telefoon kasta", "Ku soo noqo ID + PIN markaad rabto")
                }
                Gap(4)
                BigButton("Bilow — samee akoonkayga", { msg = ""; stage = "creating" })
                GhostButton("Waxaan haystaa ID iyo PIN", { msg = ""; stage = "login" })
            }
            "creating" -> {
                Banner("Akoonkaaga waa la sameynayaa…", PillTone.Neutral)
            }
            "show" -> {
                HeroCard {
                    Text("✅ Akoonkaaga waa diyaar", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("ID-gaaga", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                    DigitRow(newId)
                    Text("PIN-kaaga (password)", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                    DigitRow(newPin)
                }
                Banner(
                    "Qor ama sawir ka qaad ID iyo PIN-kaaga hadda. Haddii aad app-ka ka baxdo ama telefoon beddesho, " +
                        "waxaad ku soo noqon doontaa kuwan.",
                    PillTone.Warn
                )
                GhostButton("Koobi ID iyo PIN", { clipboard.setText(AnnotatedString("Nuuge1\nID: $newId\nPIN: $newPin")) })
                BigButton("Waan keydsaday — sii wad", { onDone() })
            }
            "login" -> {
                Section("Ku soo noqo") {
                    OutlinedTextField(
                        loginId, { loginId = it.filter { c -> c.isDigit() }.take(5) },
                        label = { Text("ID-gaaga") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        loginPin, { loginPin = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("PIN (4 lambar)") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                BigButton("Ku gal", {
                    if (loginId.length < 4 || loginPin.length != 4) { msg = "Geli ID-ga iyo PIN-ka 4-digit ah."; return@BigButton }
                    busy = true; msg = ""
                    scope.launch {
                        try {
                            Cloud.login(context, loginId, loginPin)
                            onDone()
                        } catch (e: Exception) {
                            msg = Cloud.errorText(e)
                        }
                        busy = false
                    }
                }, enabled = !busy)
                TextButton({ msg = ""; stage = "welcome" }) { Text("← Dib u noqo") }
            }
            "admin" -> {
                Section("Admin") {
                    OutlinedTextField(
                        adminPass, { adminPass = it },
                        label = { Text("Password-ka admin-ka") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                BigButton("Admin gal", {
                    busy = true; msg = ""
                    scope.launch {
                        try {
                            Cloud.adminLogin(context, adminPass)
                            adminPass = ""
                            onDone()
                        } catch (e: Exception) {
                            msg = Cloud.errorText(e)
                        }
                        busy = false
                    }
                }, enabled = !busy && adminPass.isNotEmpty())
                TextButton({ msg = ""; stage = "welcome" }) { Text("← Dib u noqo") }
            }
        }
        if (msg.isNotBlank()) Banner(msg, PillTone.Bad)
    }
    }
}

@Composable
private fun FeatureRow(icon: String, title: String, sub: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        IconBadge(icon, size = 46)
        Column {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Kaarka akoonka: ID, PIN, koobi, ka bax (digniin ku jirto). */
@Composable
fun AccountCard(onSignedOut: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showPin by remember { mutableStateOf(false) }
    var confirmOut by remember { mutableStateOf(false) }
    val id = Cloud.myId(context)
    val pin = Cloud.myPin(context)
    if (id.isBlank()) return
    Section("Akoonkaaga") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ID", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(id, fontSize = 26.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f)) {
                Text("PIN", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    if (showPin) pin else "••••", fontSize = 26.sp, fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton(if (showPin) "Qari PIN" else "Muuji PIN", { showPin = !showPin }, Modifier.weight(1f))
            GhostButton("Koobi", { clipboard.setText(AnnotatedString("Nuuge1\nID: $id\nPIN: $pin")) }, Modifier.weight(1f))
        }
        TextButton({ confirmOut = true }) { Text("Ka bax (Sign out)", color = MaterialTheme.colorScheme.error) }
    }
    if (confirmOut) {
        AlertDialog(
            onDismissRequest = { confirmOut = false },
            title = { Text("Ka bax?") },
            text = {
                Text(
                    "Hubi inaad kaydsatay ID: $id iyo PIN: $pin. Subscription-kaagu wuu sii socdaa, " +
                        "waxaadna ku soo noqon kartaa ID + PIN."
                )
            },
            confirmButton = { TextButton({ confirmOut = false; Cloud.signOut(context); onSignedOut() }) { Text("Ka bax") } },
            dismissButton = { TextButton({ confirmOut = false }) { Text("Maya") } }
        )
    }
}

/** Kaarka xaaladda subscription-ka: maalmaha iyo saacadaha hadhay, progress, digniin. */
@Composable
fun SubStatusCard(tick: Int, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    @Suppress("UNUSED_VARIABLE") val refresh = tick
    val admin = Cloud.isAdmin(ctx)
    val free = Cloud.free(ctx)
    val left = Cloud.remainingMs(ctx)
    val active = left > 0L
    val id = Cloud.myId(ctx)
    when {
        admin || free -> HeroCard(modifier, GoldBrush) {
            Text(if (admin) "👑 Admin" else "🎁 Account BILAASH ah", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color(0xFF3B2A00))
            Text(
                if (admin) "Waqti xad ah ma laha." else "Waqtiga lama tirinayo.",
                color = Color(0xFF3B2A00).copy(alpha = 0.8f)
            )
        }
        active -> {
            val l = SubClock.split(left)
            HeroCard(modifier) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill("Subscription: shidan", PillTone.Good)
                    Box(Modifier.weight(1f))
                    if (id.isNotBlank()) Text("ID $id", color = Color.White.copy(alpha = 0.75f), fontWeight = FontWeight.SemiBold)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${l.days}", fontSize = 64.sp, fontWeight = FontWeight.Black, color = Color.White)
                    Text(
                        if (l.days == 1L) "maalin" else "maalmood",
                        Modifier.padding(start = 8.dp, bottom = 12.dp),
                        fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.9f)
                    )
                }
                Text(
                    "${l.hours} saac · ${l.minutes} daqiiqo oo dheeraad ah",
                    color = Color.White.copy(alpha = 0.9f), fontWeight = FontWeight.Medium
                )
                LinearProgressIndicator(
                    progress = { Cloud.fraction(ctx) },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                    color = Color(0xFF7BF0B4),
                    trackColor = Color.White.copy(alpha = 0.18f)
                )
                Text("Wuxuu dhamaanayaa: ${Cloud.endText(ctx)}", fontSize = 13.sp, color = Color.White.copy(alpha = 0.75f))
                if (SubClock.lastDay(Cloud.subUntil(ctx), Cloud.now(ctx))) {
                    Banner("⏰ 24 saac ka yar ayaa hadhay. Cusboonaysii si aanay kuu go'in.", PillTone.Warn)
                }
            }
        }
        else -> HeroCard(modifier, HeroBrush) {
            Pill("Subscription ma jiro", PillTone.Warn)
            Text("Waqtigaagu wuu dhammaaday ama weli ma bilaabin.", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text("Dooro qorshe hoose si aad u furto app-ka.", color = Color.White.copy(alpha = 0.8f))
        }
    }
}

@Composable
private fun PlanCard(plan: Plan, price: Double, perDay: Double, best: Boolean, enabled: Boolean, onPick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(if (best) 2.dp else 1.dp, if (best) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(plan.label, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (best) Pill("⭐ Ugu faa'iido badan", PillTone.Warn)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(fmtUsd(price), fontSize = 38.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                Text(
                    "  ≈ ${fmtUsd(perDay)} / maalin", Modifier.padding(bottom = 8.dp),
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(plan.note, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Gap(4)
            BigButton("Dooro ${plan.label}", onPick, enabled = enabled)
        }
    }
}

/** Subscription: dooro qorshe -> Zaad/eDahab -> USSD -> "Process successful" -> admin ansixiyo -> isla markiiba furma. */
@Composable
fun SubscribeScreen(gate: Boolean, tick: Int = 0, onChanged: () -> Unit, onSignedOut: () -> Unit = {}) {
    val context = LocalContext.current
    val app = context.applicationContext
    val session = remember { PaySession(app) }
    DisposableEffect(Unit) { onDispose { session.release() } }
    val st by session.state.collectAsStateWithLifecycle()
    var pick by remember { mutableStateOf<Plan?>(null) }
    var methodFor by remember { mutableStateOf<Plan?>(null) }
    var info by remember { mutableStateOf("") }
    val busy = st is PayState.Preparing || st is PayState.Waiting
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        info = "Oggolaanshaha waa la bixiyay. Mar kale dooro qorshaha."
    }

    // Qiimaha cusub + xaaladda: marka la furo, iyo 15 ilbiriqsi kasta inta lacagta la sugayo.
    LaunchedEffect(Unit) {
        Cloud.sync(app) { onChanged() }
        while (true) {
            delay(15_000)
            Cloud.sync(app) { onChanged() }
        }
    }

    fun begin(plan: Plan, method: String) {
        methodFor = null
        val required = arrayOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE)
        if (required.any { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }) {
            perms.launch(required + Manifest.permission.RECEIVE_SMS)
            return
        }
        if (!UssdReaderService.enabled(context)) {
            info = "Marka hore fur Accessibility → Nuuge1."
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        if ((app as NugeApp).auto.state.value != null) {
            info = "Marka hore STOP riix."
            return
        }
        info = ""
        session.start(plan, method)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SubStatusCard(tick)
        if (gate) Banner(Cloud.denyReason(app), PillTone.Bad)

        Text("Dooro qorshe", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        val dayPrice = Cloud.price(app, Plan.DAY)
        Plan.values().forEach { p ->
            val price = Cloud.price(app, p)
            val perDay = price / (p.ms / SubClock.DAY_MS).toDouble()
            PlanCard(p, price, perDay, best = p == Plan.WEEK && perDay < dayPrice, enabled = !busy) { pick = p }
        }
        if (info.isNotBlank()) Banner(info, PillTone.Warn)

        when (val s = st) {
            PayState.Idle -> Unit
            PayState.Preparing -> Banner("Sug…", PillTone.Neutral)
            is PayState.Waiting -> Section("Geli PIN-kaaga") {
                Text("Hubi in lacagtu tahay ${fmtUsd(s.amount)} oo loo dirayo ${s.payee} (${s.number}). Haddaysan sax ahayn, Cancel taabo.")
                Text(s.code, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                BigButton("Waan joojiyay / ma dirin", { session.cancel() }, danger = true)
            }
            is PayState.Done -> if (s.ok) {
                HeroCard(brush = GreenBrush) {
                    Text("✅ Process-ku waa guuleystay", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color(0xFF00391F))
                    Text(
                        "Lacagtaada waa la helay. Admin-ku hadda ayuu xaqiijinayaa; marka uu ansixiyo, " +
                            "subscription-kaagu isla markiiba ayuu furmayaa, waxba ma sugi doontid.",
                        color = Color(0xFF00391F)
                    )
                    LinearProgressIndicator(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                        color = Color(0xFF00391F), trackColor = Color(0xFF00391F).copy(alpha = 0.2f)
                    )
                }
            } else Section("❌ Lama xaqiijin") {
                Text(s.text)
                BigButton("Dib u day", { session.reset() })
            }
        }
        if (!busy) GhostButton("↻ Hubi xaaladda", { Cloud.sync(app) { onChanged() } })
        if (gate) AccountCard(onSignedOut)
    }

    pick?.let { p ->
        AlertDialog(
            onDismissRequest = { pick = null },
            title = { Text("${p.label} — ${fmtUsd(Cloud.price(app, p))}") },
            text = { Text("Ma hubtaa inaad iska diiwaan gelisid? ${p.note}") },
            confirmButton = { TextButton({ methodFor = p; pick = null }) { Text("Haa") } },
            dismissButton = { TextButton({ pick = null }) { Text("Maya") } }
        )
    }
    methodFor?.let { p ->
        AlertDialog(
            onDismissRequest = { methodFor = null },
            title = { Text("Maxaad ku bixinaysaa?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${p.label} — ${fmtUsd(Cloud.price(app, p))}")
                    if (Cloud.setting(app, "zaadOn") == "1") BigButton("ZAAD", { begin(p, "zaad") })
                    if (Cloud.setting(app, "edahabOn") == "1") BigButton("eDahab", { begin(p, "edahab") })
                }
            },
            confirmButton = {},
            dismissButton = { TextButton({ methodFor = null }) { Text("Cancel") } }
        )
    }
}
