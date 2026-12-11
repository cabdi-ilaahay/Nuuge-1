@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.xamse.nuge.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xamse.nuge.BuildConfig
import com.xamse.nuge.core.Service
import com.xamse.nuge.data.PinStore
import com.xamse.nuge.data.Repository
import com.xamse.nuge.phone.AutoRunner
import com.xamse.nuge.phone.Sims
import com.xamse.nuge.phone.UssdReaderService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NugeRoot(repo: Repository, auto: AutoRunner, pins: PinStore) {
    MaterialTheme(colorScheme = NugeColors) {
        Surface(Modifier.fillMaxSize()) {
            var splash by rememberSaveable { mutableStateOf(true) }
            var screen by rememberSaveable { mutableStateOf("home") }
            LaunchedEffect(Unit) { delay(700); splash = false }

            if (splash) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text("NUUGE1", fontSize = 48.sp, fontWeight = FontWeight.Black, color = NugeColors.primary)
                }
                return@Surface
            }
            BackHandler(screen != "home") { screen = "home" }
            val service = Service.values().firstOrNull { it.name == screen }
            val title = service?.title ?: when (screen) {
                "settings" -> "Settings"
                "help" -> "Caawimaad iyo About"
                else -> "Nuuge1"
            }
            Scaffold(topBar = {
                TopAppBar(
                    title = { Text(title) },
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
                        else -> Home { screen = it.name }
                    }
                }
            }
        }
    }
}

@Composable
private fun Home(open: (Service) -> Unit) = Column(Modifier.padding(16.dp)) {
    Text("Dooro adeegga")
    Service.values().forEach { service ->
        Card(onClick = { open(service) }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Phone, null, tint = NugeColors.primary)
                Column(Modifier.padding(start = 16.dp)) {
                    Text("With ${service.title}", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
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
            }) { Text("Bixi oggolaanshaha") }
        }
        Section("Akhriska jawaabta USSD") {
            Text(
                "Daar 'Nuuge1: akhriska jawaabta USSD' (Accessibility). Haddii Android diido, " +
                    "App info > ⋮ > Allow restricted settings. La'aantiis natiijada gacanta ayaad ku xulanaysaa."
            )
            Text(if (UssdReaderService.enabled(context)) "Xaalad: Waa shidan yahay" else "Xaalad: Waa dansan yahay")
            Button({ context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Fur Settings") }
        }
        Section("Battery") {
            val free = remember(refresh) {
                context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
            }
            Text(if (free) "Nuuge1 lama xaddido." else "Android wuu joojin karaa Nuuge1. Ka dhig 'Don\'t optimize'.")
            Button({ context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }) {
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
                OutlinedButton({ clearTarget = s }) { Text("Clear All: ${s.title}") }
            }
        }
        Text("Automatic Stop Time, SIM-ka, format-ka iyo xogta waxaad ka maamushaa bogga adeeg kasta.")
        Spacer(Modifier.height(8.dp))
        Text("Nuuge1 ${BuildConfig.VERSION_NAME}")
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
