@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.xamse.nuge.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xamse.nuge.core.Amounts
import com.xamse.nuge.core.NumberStatus
import com.xamse.nuge.core.Raise
import com.xamse.nuge.core.Service
import com.xamse.nuge.core.TxStatus
import com.xamse.nuge.core.Ussd
import com.xamse.nuge.data.NumberRow
import com.xamse.nuge.data.PinStore
import com.xamse.nuge.data.Prepared
import com.xamse.nuge.data.Repository
import com.xamse.nuge.data.RunState
import com.xamse.nuge.data.ServiceConfig
import com.xamse.nuge.data.TxRow
import com.xamse.nuge.phone.AutoRunner
import com.xamse.nuge.phone.Sims
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val tabs = listOf("Guud", "Numbers", "Liisaska", "Taariikh", "Settings")

@Composable
fun ServiceScreen(repo: Repository, auto: AutoRunner, pins: PinStore, service: Service) {
    var tab by rememberSaveable(service) { mutableStateOf(0) }
    val config by repo.prefs.config(service).collectAsStateWithLifecycle()
    val numbersFlow = remember(service) { repo.dao.numbersFlow(service) }
    val txFlow = remember(service) { repo.dao.txFlow(service) }
    val numbers by numbersFlow.collectAsStateWithLifecycle(null)
    val txs by txFlow.collectAsStateWithLifecycle(null)
    var message by remember { mutableStateOf<String?>(null) }
    var profile by remember { mutableStateOf<String?>(null) }
    var resolving by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(service) { while (true) { repo.enforceStopTimes(); delay(15_000) } }

    Column(Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = tab,
            edgePadding = 8.dp,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            val icons = listOf(
                Icons.Default.Home, Icons.Default.Person, Icons.Default.List,
                Icons.Default.DateRange, Icons.Default.Settings
            )
            tabs.forEachIndexed { i, name ->
                Tab(tab == i, { tab = i }, text = { Text(name) }, icon = { Icon(icons[i], null) })
            }
        }
        val n = numbers
        val t = txs
        if (n == null || t == null) {
            CircularProgressIndicator(Modifier.padding(32.dp))
        } else when (tab) {
            0 -> Dashboard(repo, auto, pins, service, config, n, t, { message = it }, { resolving = it })
            1 -> Numbers(repo, service, n, { message = it }, { profile = it })
            2 -> Lists(repo, n, t, { profile = it }, { resolving = it })
            3 -> History(t) { resolving = it }
            else -> ServiceSettings(repo, service, config) { message = it }
        }
    }

    message?.let {
        AlertDialog(
            onDismissRequest = { message = null },
            text = { Text(it) },
            confirmButton = { TextButton({ message = null }) { Text("OK") } }
        )
    }
    profile?.let { phone ->
        Profile(phone, numbers.orEmpty(), txs.orEmpty()) { profile = null }
    }
    resolving?.let { id ->
        val tx = txs?.firstOrNull { it.id == id }
        if (tx != null && (tx.status == TxStatus.PENDING || tx.status == TxStatus.REVIEW)) {
            Resolve(repo, tx) { resolving = null }
        }
    }
}

@Composable
private fun Dashboard(
    repo: Repository,
    auto: AutoRunner,
    pins: PinStore,
    service: Service,
    config: ServiceConfig,
    numbers: List<NumberRow>,
    txs: List<TxRow>,
    say: (String) -> Unit,
    resolve: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val permissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.CALL_PHONE] == false || result[Manifest.permission.READ_PHONE_STATE] == false) {
            say("Oggolaanshaha taleefanka lama bixin. Ka fur Android Settings > Apps > Nuuge1.")
        } else {
            say("Oggolaanshaha waa la bixiyay. Mar kale riix Start.")
        }
    }

    var pin by remember(service) { mutableStateOf(pins.load(service)) }
    val pending = txs.firstOrNull { it.status == TxStatus.PENDING }
    val success = txs.filter { it.status == TxStatus.SUCCESS }
    val limited = repo.limitActive(service)
    val autoState by auto.state.collectAsStateWithLifecycle()
    val running = config.state == RunState.RUNNING

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (limited) Section("Daily Limit Reached") {
            Text("${time(config.limitAt)}\n${config.limitText}")
            TextButton({ repo.clearLimit(service) }) { Text("Waan hubiyay, dib u fur") }
        }
        Section(if (running) "Hawsha waa socotaa" else "Diyaar") {
            val progress = autoState
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Pill(if (running) "Socda" else "Joogsan", if (running) PillTone.Good else PillTone.Neutral)
                if (progress != null && progress.service == service) {
                    Text("Guul: SLSh ${money(progress.sent)}", fontWeight = FontWeight.SemiBold)
                }
            }
            BigButton(
                text = if (running) "Stop" else "Start",
                danger = running,
                onClick = {
                    if (running) {
                        repo.stop(service)
                    } else {
                        val granted = listOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE)
                            .all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
                        if (!granted) {
                            permissions.launch(
                                buildList {
                                    add(Manifest.permission.CALL_PHONE)
                                    add(Manifest.permission.READ_PHONE_STATE)
                                    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                                }.toTypedArray()
                            )
                        } else {
                            scope.launch { auto.start(service, pin)?.let(say) }
                        }
                    }
                }
            )
        }

        Section("Lacagta iyo PIN") {
            OutlinedTextField(
                value = config.amount,
                onValueChange = { v -> repo.prefs.update(service) { it.copy(amount = v.filter { c -> c.isDigit() || c == ',' }) } },
                label = { Text("Lacagta SLSh") },
                supportingText = { Text(if (config.raiseEnabled) "Bilowga otomaatiga ah waa 10,000 SLSh; kordhintu waxay ku dhammaanaysaa ${money(config.raiseCap)}." else "Waa la xasuustaa ilaa aad beddesho.") },
                enabled = pending == null && !running && !config.raiseEnabled,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pin,
                onValueChange = { v ->
                    val clean = v.filter { c -> c in '0'..'9' }.take(8)
                    pin = clean
                    pins.save(service, clean)
                },
                label = { Text("PIN") },
                supportingText = { Text("Waa la xasuustaa (si ammaan ah loo qarxiyay) ilaa aad beddesho ama masaxdo.") },
                enabled = !running,
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Section("Kordhinta lacagta") {
            Text(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, text = "Nidaamku wuxuu ka bilaabmaa 10,000 SLSh. Guul kasta hal tallaabo ayuu kor ugu kacayaa: 10,000 → 20,000 → 40,000 → 60,000 → 80,000 → 100,000 (ama xadka aad dejiso hoose). Haddii lacag la waayo (ka sarreysa 10,000), isla number-ka ayuu dib ugu noqonayaa 10,000, kadibna kor ma bilaabmo: 10,000 ayuu celcelinayaa ilaa la waayo. Haddii 10,000 la waayo, number-ka wareeggaas ayuu ka gudbayaa, balse liiska wuu ku sii jiraa.")
            FilterChip(
                config.raiseEnabled,
                { repo.prefs.update(service) { it.copy(raiseEnabled = !it.raiseEnabled) } },
                { Text(if (config.raiseEnabled) "Kordhin: Shid" else "Kordhin: Dansan") },
                enabled = !running
            )
            OutlinedTextField(
                value = config.raiseMax,
                onValueChange = { v -> repo.prefs.update(service) { it.copy(raiseMax = v.filter { c -> c.isDigit() || c == ',' }) } },
                label = { Text("Xadka ugu badan (SLSh)") },
                supportingText = {
                    val typed = Amounts.parse(config.raiseMax)
                    Text(
                        if (typed == null || typed < Raise.BASE || typed > Raise.ABSOLUTE_MAX)
                            "Geli 10,000 ilaa ${money(Raise.ABSOLUTE_MAX)}. Hadda waxaa la isticmaalayaa: ${money(config.raiseCap)}."
                        else "Kordhintu waxay ku dhammaanaysaa ${money(config.raiseCap)} SLSh."
                    )
                },
                isError = Amounts.parse(config.raiseMax).let { it == null || it < Raise.BASE || it > Raise.ABSOLUTE_MAX },
                enabled = !running,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Section("Automatic Stop Time") {
            val m = config.stopMinutes
            Text(if (m < 0) "Lama dejin: wuxuu socdaa ilaa aad Stop riixdo" else "Wuxuu istaagayaa: %02d:%02d".format(m / 60, m % 60))
            Row {
                TextButton({
                    TimePickerDialog(context, { _, h, min -> repo.setStopTime(service, h * 60 + min) },
                        if (m < 0) 18 else m / 60, if (m < 0) 0 else m % 60, true).show()
                }) { Text("Dooro waqti") }
                TextButton({ repo.setStopTime(service, -1) }, enabled = m >= 0) { Text("Tirtir") }
            }
        }

        if (pending != null) Section("Natiijo ayaa la sugayaa") {
            Text("${pending.phone} · SLSh ${money(pending.slsh)}")
            pending.raw?.let { Text(it) }
            if (!running && System.currentTimeMillis() - pending.createdAt > Repository.CAPTURE_WINDOW_MS) {
                Text("Waqtigii jawaabta waa dhammaaday. Hubi SMS-ka, kadib gacanta ku xalli.")
            }
            Button({ resolve(pending.id) }, Modifier.fillMaxWidth()) { Text("Xalli natiijada") }
        }

        Section("Xaalad") {
            Stat("Hawsha", config.state.name.lowercase().replaceFirstChar { it.uppercase() })
            Stat("Number-ka socda", pending?.phone ?: "—")
            Stat("SIM", remember(config.simId) { Sims.selected(context, config.simId)?.label } ?: "—")
            Stat("Natiijadii u dambaysay", txs.firstOrNull { it.status != TxStatus.PENDING }?.status?.name ?: "—")
            Stat("Daily Limit", if (limited) "La gaaray" else "Maya")
            if (config.stopAt > 0) Stat("Wuxuu istaagayaa", time(config.stopAt))
        }
        Section("Tirakoob") {
            Stat("Total numbers", numbers.size.toString())
            Stat("Successful", numbers.count { it.status == NumberStatus.SUCCESSFUL }.toString())
            Stat("No Funds", numbers.count { it.status == NumberStatus.NO_FUNDS }.toString())
            Stat("Unwork", numbers.count { it.status == NumberStatus.UNWORK }.toString())
            Stat("Dib u eegis", txs.count { it.status == TxStatus.REVIEW }.toString())
            Stat("Transactions guulaystay", success.size.toString())
            Stat("Total SLSh", money(success.sumOf { it.slsh }))
            Stat("Total USD", usd(success.sumOf { it.usdCents ?: 0 }))
        }
    }
}

@Composable
private fun Resolve(repo: Repository, tx: TxRow, close: () -> Unit) {
    val scope = rememberCoroutineScope()
    var raw by remember(tx.id) { mutableStateOf(tx.raw.orEmpty()) }
    var confirm by remember { mutableStateOf<TxStatus?>(null) }
    val options = listOf(
        TxStatus.SUCCESS to "Guulaystay",
        TxStatus.NO_FUNDS to "No Funds",
        TxStatus.UNWORK to "Unwork",
        TxStatus.DAILY_LIMIT to "Daily Limit",
        TxStatus.CANCELLED to "Lacag lama dirin",
        TxStatus.REVIEW to "Mar dambe eeg"
    )
    AlertDialog(
        onDismissRequest = close,
        title = { Text("${tx.phone} · SLSh ${money(tx.slsh)}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                tx.error?.let { Text(it) }
                Text("Hubi SMS-ka ama hadhaaga ka hor intaadan dooran.")
                OutlinedTextField(raw, { raw = it }, label = { Text("Jawaabta shirkadda (ikhtiyaari)") })
                options.forEach { (status, label) -> TextButton({ confirm = status }) { Text(label) } }
            }
        },
        confirmButton = { TextButton(close) { Text("Xir") } }
    )
    confirm?.let { status ->
        Confirm(
            title = "Ma hubtaa?",
            text = "Natiijada: ${options.first { it.first == status }.second}",
            yes = "Haa",
            onYes = {
                scope.launch {
                    repo.resolve(tx.id, status, raw)
                    close()
                }
            },
            onDismiss = { confirm = null }
        )
    }
}

@Composable
private fun Numbers(
    repo: Repository,
    service: Service,
    numbers: List<NumberRow>,
    say: (String) -> Unit,
    open: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf("") }
    var search by rememberSaveable { mutableStateOf("") }
    var delete by remember { mutableStateOf<NumberRow?>(null) }
    var clear by remember { mutableStateOf(false) }
    val shown = remember(numbers, search) { numbers.filter { search in it.phone } }

    Column(Modifier.padding(16.dp)) {
        OutlinedTextField(
            input, { input = it },
            label = { Text("Ku qor ama paste-garee numbers") },
            modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp)
        )
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({
                val text = input
                scope.launch {
                    val r = runCatching { repo.addNumbers(service, text) }.getOrElse {
                        return@launch say("Khalad database: ${it.message}")
                    }
                    input = r.invalid.joinToString("\n")
                    say(
                        "La daray: ${r.added.size}\nDuplicate: ${r.duplicates.size}\nKhaldan: ${r.invalid.size}" +
                            if (r.invalid.isEmpty()) "" else " (sanduuqa ayay ku hadheen)"
                    )
                }
            }, Modifier.weight(1f), enabled = input.isNotBlank()) { Text("Ku dar") }
            OutlinedButton({ clear = true }, Modifier.weight(1f), enabled = numbers.isNotEmpty()) { Text("Clear All") }
        }
        OutlinedTextField(search, { search = it }, label = { Text("Raadi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (shown.isEmpty()) Empty("Wax number ah ma jiro.")
        LazyColumn {
            items(shown, key = { it.id }) { row ->
                ListItem(
                    headlineContent = { Text(row.phone) },
                    supportingContent = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Pill(row.status.name.replace('_', ' '), numberTone(row.status))
                            row.name?.let { Text(it) }
                        }
                    },
                    trailingContent = { IconButton({ delete = row }) { Icon(Icons.Default.Delete, "Tirtir") } },
                    modifier = Modifier.clickable { open(row.phone) }
                )
                HorizontalDivider()
            }
        }
    }
    delete?.let { row ->
        Confirm("Tirtir", "Ma tirtiraa ${row.phone}?", "Tirtir", { scope.launch { repo.deleteNumber(row.id) } }) { delete = null }
    }
    if (clear) Confirm(
        "Clear All", "Dhammaan ${numbers.size} number ma tirtiraa? Taariikhdu way hadhaysaa.", "Tirtir dhammaan",
        { scope.launch { repo.clearNumbers(service) } }
    ) { clear = false }
}

@Composable
private fun Lists(
    repo: Repository,
    numbers: List<NumberRow>,
    txs: List<TxRow>,
    open: (String) -> Unit,
    resolve: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableStateOf(0) }
    val names = listOf("Successful", "No Funds", "Unwork", "Review")
    val statuses = listOf(NumberStatus.SUCCESSFUL, NumberStatus.NO_FUNDS, NumberStatus.UNWORK)

    Column(Modifier.padding(horizontal = 16.dp)) {
        FlowRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            names.forEachIndexed { i, name -> FilterChip(selected == i, { selected = i }, { Text(name) }) }
        }
        if (selected == 3) {
            val review = txs.filter { it.status == TxStatus.REVIEW }
            if (review.isEmpty()) Empty("Wax dib u eegis u baahan ma jiro.")
            LazyColumn { items(review, key = { it.id }) { TxItem(it) { resolve(it.id) } } }
        } else {
            val rows = numbers.filter { it.status == statuses[selected] }
            if (rows.isEmpty()) Empty("Liiskani waa madhan yahay.")
            LazyColumn {
                items(rows, key = { it.id }) { row ->
                    ListItem(
                        headlineContent = { Text(row.phone) },
                        supportingContent = {
                            val got = txs.filter { it.phone == row.phone && it.status == TxStatus.SUCCESS }
                            val line = if (row.status == NumberStatus.SUCCESSFUL && got.isNotEmpty())
                                "✓ Lacag la helay: SLSh ${money(got.sumOf { it.slsh })} (${got.size} jeer)" +
                                    (if (row.amount > 0) "\nXiga: SLSh ${money(row.amount)}" else "") else null
                            val text = listOfNotNull(row.name, line).joinToString("\n")
                            if (text.isNotEmpty()) Text(text)
                        },
                        trailingContent = {
                            if (row.status == NumberStatus.UNWORK) {
                                TextButton({ scope.launch { repo.releaseUnwork(row) } }) { Text("Ka saar") }
                            }
                        },
                        modifier = Modifier.clickable { open(row.phone) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun TxItem(tx: TxRow, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(tx.name ?: tx.phone, fontWeight = FontWeight.Bold) },
        trailingContent = { Pill(tx.status.name.replace('_', ' '), txTone(tx.status)) },
        supportingContent = {
            Text(
                listOfNotNull(
                    "${tx.service.title} · ${tx.phone}",
                    "SLSh ${money(tx.slsh)}" + (tx.usdCents?.let { " → ${usd(it)}" } ?: ""),
                    tx.rate?.let { "Sarif: $it" },
                    tx.balance?.let { "Hadhaa: $it" },
                    tx.reference?.let { "Ref: $it" },
                    tx.error,
                    time(tx.createdAt)
                ).joinToString("\n")
            )
        },
        modifier = Modifier.clickable(onClick = onClick)
    )
    HorizontalDivider()
}

@Composable
private fun History(txs: List<TxRow>, resolve: (String) -> Unit) {
    var raw by remember { mutableStateOf<String?>(null) }
    if (txs.isEmpty()) Empty("Weli transaction ma jiro.")
    LazyColumn {
        items(txs, key = { it.id }) { tx ->
            TxItem(tx) {
                if (tx.status == TxStatus.PENDING || tx.status == TxStatus.REVIEW) resolve(tx.id)
                else raw = tx.raw ?: "Jawaab lama kaydin."
            }
        }
    }
    raw?.let {
        AlertDialog(
            onDismissRequest = { raw = null },
            title = { Text("Jawaabta USSD") },
            text = { Text(it) },
            confirmButton = { TextButton({ raw = null }) { Text("Xir") } }
        )
    }
}

@Composable
private fun Profile(phone: String, numbers: List<NumberRow>, txs: List<TxRow>, close: () -> Unit) {
    val row = numbers.firstOrNull { it.phone == phone }
    val mine = txs.filter { it.phone == phone }
    val ok = mine.filter { it.status == TxStatus.SUCCESS }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(row?.name ?: phone) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Stat("Number", phone)
                Stat("Status", row?.status?.name ?: "—")
                Stat("Transaction u dambeeyay", mine.firstOrNull()?.let { time(it.createdAt) } ?: "—")
                Stat("Guushii u dambaysay", ok.firstOrNull()?.let { time(it.createdAt) } ?: "—")
                Stat("Successful", ok.size.toString())
                Stat("No Funds", mine.count { it.status == TxStatus.NO_FUNDS }.toString())
                Stat("Unwork", mine.count { it.status == TxStatus.UNWORK }.toString())
                Stat("Total SLSh", money(ok.sumOf { it.slsh }))
                Stat("Total USD", usd(ok.sumOf { it.usdCents ?: 0 }))
                Stat("Hadhaa u dambeeyay", mine.firstNotNullOfOrNull { it.balance } ?: "—")
                mine.take(20).forEach { Text("${time(it.createdAt)} · ${it.status.name} · ${money(it.slsh)}") }
            }
        },
        confirmButton = { TextButton(close) { Text("Xir") } }
    )
}

@Composable
private fun ServiceSettings(repo: Repository, service: Service, config: ServiceConfig, say: (String) -> Unit) {
    val context = LocalContext.current
    fun set(change: (ServiceConfig) -> ServiceConfig) = repo.prefs.update(service, change)

    fun format(change: (ServiceConfig) -> ServiceConfig) {
        repo.stop(service, "Format-ka USSD waa la beddelay.")
        set { change(it).copy(formatConfirmed = false) }
    }
    val error = Ussd.templateError(config.template)
    val sample = if (service == Service.ZAAD) "634442120" else "654442120"

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        Section("Format-ka USSD") {
            OutlinedTextField(
                config.template, { v -> format { it.copy(template = v.trim()) } },
                label = { Text("Template") }, isError = error != null, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                error ?: ("Tusaale ($sample, 20000):\n" +
                    Ussd.build(service, config.template, sample, 20000))
            )
            Text("Isbarbar dhig code-ka aad gacanta ku garaacdo.")
            if (config.formatConfirmed) Text("✓ Waa la xaqiijiyay")
            else Button({ set { it.copy(formatConfirmed = true) } }, Modifier.fillMaxWidth(), enabled = error == null) { Text("Waa sax, xaqiiji") }
        }
        Section("SIM-ka") {
            FilterChip(config.simId < 0, { set { it.copy(simId = -1) } }, { Text("Default SIM") })
            Sims.list(context).forEach { sim ->
                FilterChip(config.simId == sim.subId, { set { it.copy(simId = sim.subId) } }, { Text(sim.label) })
            }
        }
        Section("Erayada jawaabaha (comma ku kala saar)") {
            Text("Haddii jawaab dhab ah aan la aqoonsan, ku dar eray gaar u ah halkan.")
            Words("Guul", config.successWords) { v -> set { it.copy(successWords = v) } }
            Words("No Funds", config.noFundsWords) { v -> set { it.copy(noFundsWords = v) } }
            Words("Unwork", config.unworkWords) { v -> set { it.copy(unworkWords = v) } }
            Words("Daily Limit", config.limitWords) { v -> set { it.copy(limitWords = v) } }
        }
    }
}

@Composable
private fun Words(label: String, value: String, onChange: (String) -> Unit) =
    OutlinedTextField(value, onChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth())

private fun numberTone(status: NumberStatus) = when (status) {
    NumberStatus.SUCCESSFUL -> PillTone.Good
    NumberStatus.NO_FUNDS -> PillTone.Warn
    NumberStatus.UNWORK -> PillTone.Bad
    NumberStatus.NEW -> PillTone.Neutral
}

private fun txTone(status: TxStatus) = when (status) {
    TxStatus.SUCCESS -> PillTone.Good
    TxStatus.NO_FUNDS, TxStatus.PENDING, TxStatus.REVIEW -> PillTone.Warn
    TxStatus.UNWORK, TxStatus.DAILY_LIMIT -> PillTone.Bad
    TxStatus.BLOCKED, TxStatus.RETRY -> PillTone.Warn
    TxStatus.CANCELLED -> PillTone.Neutral
}
