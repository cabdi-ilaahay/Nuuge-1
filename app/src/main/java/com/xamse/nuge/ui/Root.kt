@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.xamse.nuge.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xamse.nuge.BuildConfig
import com.xamse.nuge.core.Service
import com.xamse.nuge.data.PinStore
import com.xamse.nuge.data.Repository
import com.xamse.nuge.data.RunState
import com.xamse.nuge.phone.AutoRunner
import com.xamse.nuge.phone.Sims
import com.xamse.nuge.phone.UssdReaderService
import com.xamse.nuge.sub.Cloud
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.platform.LocalContext as LocalCtx
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NugeRoot(repo: Repository, auto: AutoRunner, pins: PinStore) {
    MaterialTheme(colorScheme = NugeColors, shapes = NugeShapes) {
        Surface(Modifier.fillMaxSize()) {
            var splash by rememberSaveable { mutableStateOf(true) }
            var screen by rememberSaveable { mutableStateOf("home") }
            LaunchedEffect(Unit) { delay(700); splash = false }

            if (splash) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(96.dp).background(GreenBrush, CircleShape), Alignment.Center) {
                            Text("N", fontSize = 50.sp, fontWeight = FontWeight.Black, color = Color(0xFF00391F))
                        }
                        Text(
                            "Nuuge1",
                            Modifier.padding(top = 20.dp),
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Black,
                            color = NugeColors.primary
                        )
                        Text("Telesom · Somtel", color = NugeColors.onSurfaceVariant)
                    }
                }
                return@Surface
            }
            val ctx = LocalCtx.current
            var tick by remember { mutableIntStateOf(0) }
            val cloud = remember { Cloud.configured(ctx) }
            LaunchedEffect(Unit) { if (cloud) Cloud.sync(ctx) { tick++ } }
            // Saacad kasta 30 ilbiriqsi: waqtiga hadhay iyo xidhista marka dhammaado.
            LaunchedEffect(Unit) { while (true) { delay(30_000); tick++ } }
            val signedIn = remember(tick) { !cloud || Cloud.signedIn(ctx) }
            // Admin-ku marka uu approve gareeyo, subscription-ku isla markiiba ayuu furmaa.
            DisposableEffect(signedIn) {
                val reg = if (cloud && signedIn) Cloud.listenMe(ctx) { tick++ } else null
                onDispose { reg?.remove() }
            }
            val allowed = remember(tick) { !cloud || Cloud.access(ctx) }
            val isAdmin = remember(tick) { cloud && Cloud.isAdmin(ctx) }
            if (!signedIn) {
                Box(Modifier.fillMaxSize().systemBarsPadding()) {
                    AccountScreen { Cloud.sync(ctx) { tick++ }; tick++ }
                }
                return@Surface
            }
            if (!allowed) {
                Box(Modifier.fillMaxSize().systemBarsPadding()) { SubscribeScreen(gate = true, tick = tick, onChanged = { tick++ }, onSignedOut = { tick++ }) }
                return@Surface
            }
            BackHandler(screen != "home") { screen = "home" }
            val service = Service.values().firstOrNull { it.name == screen }
            val title = service?.title ?: when (screen) {
                "settings" -> "Settings"
                "help" -> "Caawimaad iyo About"
                "subscribe" -> "Subscription"
                "admin" -> "Admin"
                else -> "Nuuge1"
            }
            Scaffold(topBar = {
                TopAppBar(
                    title = { Text(title, fontWeight = FontWeight.Black, fontSize = 22.sp) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    navigationIcon = {
                        if (screen != "home") IconButton({ screen = "home" }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Dib u noqo")
                        }
                    },
                    actions = {
                        if (screen == "home") {
                            IconButton({ screen = "help" }) { Icon(Icons.Default.Info, "Caawimaad") }
                            IconButton({ screen = "settings" }) { Icon(Icons.Default.Settings, "Settings") }
                        }
                    }
                )
            }) { padding ->
                Box(Modifier.padding(padding).fillMaxSize()) {
                    when {
                        service != null -> ServiceScreen(repo, auto, pins, service)
                        screen == "settings" -> GeneralSettings(repo)
                        screen == "help" -> Help()
                        screen == "subscribe" && cloud -> SubscribeScreen(gate = false, tick = tick, onChanged = { tick++ })
                        screen == "admin" && isAdmin -> AdminScreen()
                        else -> Home(repo, cloud, isAdmin, tick, { screen = "subscribe" }, { screen = "admin" }, { tick++ }) { screen = it.name }
                    }
                }
            }
        }
    }
}

@Composable
private fun Home(
    repo: Repository,
    cloud: Boolean,
    isAdmin: Boolean,
    tick: Int,
    openSub: () -> Unit,
    openAdmin: () -> Unit,
    onSignedOut: () -> Unit,
    open: (Service) -> Unit
) {
    val homeCtx = LocalCtx.current
    Column(
        Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!cloud) Banner(
            "Subscription: Firebase lama dhigin (google-services.json ma jiro), app-ku si bilaash ah ayuu u shaqeynayaa.",
            PillTone.Warn
        ) else {
            SubStatusCard(tick)
            if (isAdmin) BigButton("👑 Admin dashboard", openAdmin)
            else if (Cloud.remainingMs(homeCtx) > 0L || Cloud.free(homeCtx)) GhostButton("Cusboonaysii subscription", openSub)
            else BigButton("Subscribe", openSub)
        }
        Text("Adeegyada", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Service.values().forEach { service ->
            val config by repo.prefs.config(service).collectAsStateWithLifecycle()
            val running = config.state == RunState.RUNNING
            Card(
                onClick = { open(service) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(54.dp).background(GreenBrush, CircleShape), Alignment.Center) {
                        Icon(Icons.Default.Phone, null, tint = Color(0xFF00391F))
                    }
                    Column(Modifier.padding(start = 16.dp).weight(1f)) {
                        Text(service.title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Riix si aad u furto",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Pill(if (running) "Socda" else "Joogsan", if (running) PillTone.Good else PillTone.Neutral)
                }
            }
        }
        if (cloud && !isAdmin) AccountCard(onSignedOut)
    }
}

@Composable
private fun GeneralSettings(repo: Repository) {
    val context = LocalContext.current
    val app by repo.prefs.app.collectAsStateWithLifecycle()
    var refresh by remember { mutableStateOf(0) }
    var clearTarget by remember { mutableStateOf<Service?>(null) }
    val scope = rememberCoroutineScope()
    val permissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refresh++ }
    val sims = remember(refresh) { Sims.list(context) }
    val defaultSim = remember(refresh) { Sims.selected(context, -1) }

    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
        Section("SIM") {
            if (sims.isEmpty()) Text("SIM lama arkin ama oggolaansho lama bixin.")
            sims.forEach { Text(it.label) }
            if (sims.size > 1) Text("Dual SIM ayaa la isticmaalayaa.")
            Text("Default: ${defaultSim?.label ?: "lama dejin"}")
            Button({
                val list = mutableListOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE)
                if (Build.VERSION.SDK_INT >= 33) list.add(Manifest.permission.POST_NOTIFICATIONS)
                permissions.launch(list.toTypedArray())
            }, Modifier.fillMaxWidth()) { Text("Bixi oggolaanshaha") }
        }
        Section("Akhriska jawaabta USSD") {
            Text(
                "Haddii Android ku yiraahdo 'Restricted setting', sidan samee:\n" +
                    "1. Taabo 'Fur Accessibility', dooro 'Nuuge1: akhriska jawaabta USSD', isku day inaad daarto, kadibna OK.\n" +
                    "2. Taabo 'Fur App info', kadibna ⋮ (sare midig) > Allow restricted settings.\n" +
                    "3. Dib ugu noqo Accessibility oo daar. La'aantiis natiijada gacanta ayaad ku xulanaysaa."
            )
            val readerOn = UssdReaderService.enabled(context)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Xaalad")
                Pill(if (readerOn) "Shidan" else "Dansan", if (readerOn) PillTone.Good else PillTone.Warn)
            }
            Button({ context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, Modifier.fillMaxWidth()) {
                Text("1. Fur Accessibility")
            }
            OutlinedButton({
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                )
            }, Modifier.fillMaxWidth()) { Text("2. Fur App info (Allow restricted settings)") }
        }
        Section("Battery") {
            val free = remember(refresh) {
                context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
            }
            Text(if (free) "Nuuge1 lama xaddido." else "Android wuu joojin karaa Nuuge1. Ka dhig 'Don\'t optimize'.")
            Button(
                { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) },
                Modifier.fillMaxWidth()
            ) {
                Text("Fur Battery settings")
            }
        }
        Section("Ogeysiisyada") {
            Toggle("Notifications", app.notifications) { repo.prefs.updateApp(app.copy(notifications = it)) }
            Toggle("Cod (sound)", app.sound) { repo.prefs.updateApp(app.copy(sound = it)) }
        }
        Section("Xogta (Data)") {
            Text("Numbers-ka adeeg kasta si gaar ah ayaa loo tirtiraa. Taariikhda transaction-nada lama tirtiro.")
            Service.values().forEach { s ->
                OutlinedButton({ clearTarget = s }, Modifier.fillMaxWidth()) { Text("Clear All: ${s.title}") }
            }
        }
        Text(
            "Automatic Stop Time, SIM-ka, format-ka iyo xogta waxaad ka maamushaa bogga adeeg kasta.",
            Modifier.padding(top = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Text("Nuuge1 ${BuildConfig.VERSION_NAME}", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    clearTarget?.let { s ->
        Confirm(
            title = "Clear All",
            text = "Dhammaan numbers-ka ${s.title} ma tirtiraa? Taariikhdu way hadhaysaa.",
            yes = "Tirtir dhammaan",
            onYes = { scope.launch { repo.clearNumbers(s) } },
            onDismiss = { clearTarget = null }
        )
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }

@Composable
private fun Help() = Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
    Section("Sida loo isticmaalo") {
        Text(
            "1. Bixi oggolaanshaha, oo daar Accessibility (Settings).\n" +
                "2. Fur Telesom ama Somtel, tab-ka Settings ku xaqiiji format-ka USSD.\n" +
                "3. Ku paste-garee numbers-ka (tab-ka Numbers).\n" +
                "4. Bogga Guud geli lacagta iyo PIN-ka (mar keliya, waa la xasuustaa).\n" +
                "5. Riix Start: wuxuu garaacaa code-ka, geliyaa PIN-ka, riixaa Send iyo OK, kadibna number xiga. " +
                "Riix Stop si aad u joojiso, ama dooro Automatic Stop Time."
        )
    }
    Section("Ammaanka iyo sirta") {
        Text(
            "PIN-ka waa la xasuustaa, laakiin si qarsoon (AES, fure Android Keystore ku jira), plain text ma aha. " +
                "Wuxuu ku jiraa telefoonkan oo keliya; Internet permission ma leh. " +
                "Start wuxuu lacagta u diraa numbers kasta isaga oo aan mid kasta ku weydiin."
        )
    }
    Section("Xaddidaad") {
        Text(
            "Android iyo shirkadaha ayaa xaddida USSD-ga. Haddii jawaabta aan la akhrin karin, " +
                "natiijada gacanta ku xul ama paste-garee."
        )
    }
}
