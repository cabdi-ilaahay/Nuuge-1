@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.xamse.nuge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.xamse.nuge.sub.Cloud
import com.xamse.nuge.sub.Plan
import com.xamse.nuge.sub.SubClock
import com.xamse.nuge.sub.await
import com.xamse.nuge.sub.dbl
import com.xamse.nuge.sub.fmtAmt
import com.xamse.nuge.sub.fmtUsd
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun day(ts: Long) = if (ts <= 0) "—" else time(ts)

/** Admin dashboard. Ammaanka dhabta ah waa firestore.rules (email-ka admin-ka kaliya). */
@Composable
fun AdminScreen() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var payingCount by remember { mutableIntStateOf(0) }
    val tabs = listOf("Paying", "Failed", "Approved", "Users", "Dakhliga", "Settings")

    // Tirada lacagaha sugaya: waqtiga dhabta ah.
    DisposableEffect(Unit) {
        val reg = Cloud.db.collection(Cloud.PAYMENTS).whereEqualTo("status", "paying")
            .addSnapshotListener { snap, _ -> payingCount = snap?.size() ?: 0 }
        onDispose { reg.remove() }
    }

    Column(Modifier.fillMaxSize()) {
        HeroCard(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), GoldBrush) {
            Text("👑 Admin", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color(0xFF3B2A00))
            Text(
                if (payingCount > 0) "$payingCount lacag ayaa kugu sugaya ansixinta." else "Lacag sugaysa ma jirto hadda.",
                color = Color(0xFF3B2A00).copy(alpha = 0.85f), fontWeight = FontWeight.Medium
            )
        }
        ScrollableTabRow(
            selectedTabIndex = tab, edgePadding = 8.dp,
            containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.primary
        ) {
            tabs.forEachIndexed { i, t ->
                Tab(
                    selected = tab == i, onClick = { tab = i },
                    text = { Text(if (i == 0 && payingCount > 0) "$t ($payingCount)" else t, fontWeight = FontWeight.SemiBold) }
                )
            }
        }
        when (tab) {
            0 -> PaymentsTab("paying")
            1 -> PaymentsTab("failed")
            2 -> PaymentsTab("approved")
            3 -> UsersTab()
            4 -> IncomeTab()
            else -> AdminSettingsTab()
        }
    }
}

@Composable
private fun PaymentsTab(status: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rows by remember(status) { mutableStateOf<List<DocumentSnapshot>?>(null) }
    var users by remember { mutableStateOf<Map<String, DocumentSnapshot>>(emptyMap()) }
    var error by remember { mutableStateOf("") }
    var done by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Pair<DocumentSnapshot, Boolean>?>(null) }

    // Waqtiga dhabta ah: lacag cusub marka ay timaado ayay halkan ka muuqataa.
    DisposableEffect(status) {
        val reg = Cloud.db.collection(Cloud.PAYMENTS).whereEqualTo("status", status)
            .addSnapshotListener { snap, e ->
                if (e != null) {
                    error = e.message ?: "Error"
                } else {
                    error = ""
                    rows = snap?.documents?.sortedByDescending { it.getLong("createdAt") ?: 0L }?.take(100)
                }
            }
        onDispose { reg.remove() }
    }
    LaunchedEffect(rows?.size) {
        try {
            users = Cloud.db.collection(Cloud.USERS).get().await().documents.associateBy { it.id }
        } catch (e: Exception) {
            error = e.message ?: "Error"
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (error.isNotBlank()) Banner(error, PillTone.Bad)
        if (done.isNotBlank()) Banner(done, PillTone.Good)
        val list = rows
        if (list == null && error.isBlank()) Text("…", Modifier.padding(16.dp))
        if (list != null && list.isEmpty()) Empty("Waxba ma jiraan.")
        if (list != null) LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(list, key = { it.id }) { d ->
                val u = users[d.getString("uid")]
                val uid = d.getString("userId") ?: u?.getString("id") ?: "?"
                val plan = Plan.of(d.getString("plan"))
                val amount = d.getDouble("amount") ?: 0.0
                val expected = plan?.let { Cloud.price(context, it) } ?: -1.0
                val method = (d.getString("method") ?: "?").let { if (it == "zaad") "ZAAD" else if (it == "edahab") "eDahab" else it }
                Section("ID $uid") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Pill(method, PillTone.Neutral)
                        Pill(plan?.label ?: "?", PillTone.Good)
                        Box(Modifier.weight(1f))
                        Text(fmtUsd(amount), fontSize = 24.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(day(d.getLong("createdAt") ?: 0L), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val msg = d.getString("message") ?: ""
                    if (msg.isNotBlank()) {
                        Box(
                            Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.25f), RoundedCornerShape(14.dp)).padding(12.dp)
                        ) { Text(msg, fontSize = 12.sp) }
                    }
                    if (Math.abs(expected - amount) > 0.001) {
                        Banner("⚠ Lacagtu ma waafaqsana qiimaha (${fmtUsd(expected)})", PillTone.Warn)
                    }
                    if (status != "approved") {
                        BigButton("✓ Approve", { confirm = d to true })
                        GhostButton("Reject", { confirm = d to false })
                    }
                }
            }
        }
    }

    confirm?.let { (d, approve) ->
        val label = "ID " + (d.getString("userId") ?: users[d.getString("uid")]?.getString("id") ?: "?")
        Confirm(
            if (approve) "Approve" else "Reject",
            if (approve) "$label: ma xaqiijisay in lacagtu ku soo gaartay? Subscription-ka isla markiiba ayaa furmaya." else "$label: Reject?",
            if (approve) "Approve" else "Reject",
            {
                scope.launch {
                    try {
                        if (approve) approvePayment(d) else d.reference.update("status", "rejected").await()
                        done = if (approve) "✅ $label waa la ansixiyay, subscription-kiisa waa furan yahay." else "$label waa la diiday."
                    } catch (e: Exception) {
                        error = e.message ?: "Error"
                    }
                }
            },
            { confirm = null }
        )
    }
}

private suspend fun approvePayment(d: DocumentSnapshot) {
    val uid = d.getString("uid") ?: return
    val userRef = Cloud.db.collection(Cloud.USERS).document(uid)
    Cloud.db.runTransaction { t ->
        val pay = t.get(d.reference)
        val user = t.get(userRef)
        val plan = Plan.of(pay.getString("plan"))
        if (pay.getString("status") != "approved" && plan != null && user.exists()) {
            t.update(userRef, Cloud.extendFields(user, plan, System.currentTimeMillis()))
            t.update(d.reference, mapOf("status" to "approved", "updatedAt" to System.currentTimeMillis()))
        }
        null
    }.await()
}

@Composable
private fun UsersTab() {
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    var filter by remember { mutableStateOf("") }
    var all by remember { mutableStateOf<List<DocumentSnapshot>?>(null) }
    var error by remember { mutableStateOf("") }
    var manage by remember { mutableStateOf<DocumentSnapshot?>(null) }

    LaunchedEffect(reload) {
        error = ""
        try {
            all = Cloud.db.collection(Cloud.USERS).orderBy("createdAt", Query.Direction.DESCENDING).get().await().documents
        } catch (e: Exception) {
            error = e.message ?: "Error"
        }
    }
    val now = System.currentTimeMillis()
    val list = all
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (error.isNotBlank()) Banner(error, PillTone.Bad)
        if (list == null) { if (error.isBlank()) Text("…", Modifier.padding(16.dp)); return@Column }
        val active = list.count { (it.getLong("subUntil") ?: 0L) > now || it.getBoolean("free") == true }
        Text(
            "Dhammaan: ${list.size} · Active/Free: $active", Modifier.padding(vertical = 8.dp),
            fontWeight = FontWeight.SemiBold
        )
        OutlinedTextField(
            filter, { filter = it }, label = { Text("Raadi ID") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        val shown = list.filter { d -> (d.getString("id") ?: "").contains(filter.trim()) }.take(100)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(shown, key = { it.id }) { d ->
                val until = d.getLong("subUntil") ?: 0L
                val tone: PillTone
                val state: String
                when {
                    d.getBoolean("blocked") == true -> { state = "⛔ Blocked"; tone = PillTone.Bad }
                    d.getBoolean("free") == true -> { state = "🎁 Free"; tone = PillTone.Good }
                    until > now -> { state = "✅ " + SubClock.label(until - now); tone = PillTone.Good }
                    else -> { state = "Subscription ma leh"; tone = PillTone.Neutral }
                }
                Section("ID ${d.getString("id") ?: "?"}") {
                    Pill(state, tone)
                    Text(
                        "PIN: ${d.getString("pin") ?: "?"}\nv${d.getLong("appVersion")} · ${day(d.getDate("lastSeen")?.time ?: 0L)}" +
                            (if (until > now) "\nDhamaanaya: ${day(until)}" else ""),
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GhostButton("Maamul", { manage = d })
                }
            }
        }
    }

    manage?.let { d ->
        val free = d.getBoolean("free") == true
        val blocked = d.getBoolean("blocked") == true
        val items = listOf(
            "+1 maalin", "+1 usbuuc", if (free) "Ka qaad Free" else "Ka dhig Free",
            if (blocked) "Unblock" else "Block", "Jooji subscription", "Tirtir user"
        )
        AlertDialog(
            onDismissRequest = { manage = null },
            title = { Text("ID ${d.getString("id") ?: "?"}") },
            text = {
                Column {
                    items.forEachIndexed { i, label ->
                        TextButton({
                            manage = null
                            scope.launch {
                                try {
                                    when (i) {
                                        0 -> d.reference.update(Cloud.extendFields(d, Plan.DAY, System.currentTimeMillis())).await()
                                        1 -> d.reference.update(Cloud.extendFields(d, Plan.WEEK, System.currentTimeMillis())).await()
                                        2 -> d.reference.update("free", !free).await()
                                        3 -> d.reference.update("blocked", !blocked).await()
                                        4 -> d.reference.update(mapOf("subUntil" to 0L, "subFrom" to 0L)).await()
                                        else -> d.reference.delete().await()
                                    }
                                    reload++
                                } catch (e: Exception) {
                                    error = e.message ?: "Error"
                                }
                            }
                        }) { Text(label) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton({ manage = null }) { Text("Xidh") } }
        )
    }
}

@Composable
private fun IncomeTab() {
    var docs by remember { mutableStateOf<List<DocumentSnapshot>?>(null) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        try {
            docs = Cloud.db.collection(Cloud.PAYMENTS).whereEqualTo("status", "approved").get().await().documents
        } catch (e: Exception) {
            error = e.message ?: "Error"
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (error.isNotBlank()) Banner(error, PillTone.Bad)
        val list = docs ?: run { if (error.isBlank()) Text("…"); return@Column }
        fun sum(l: List<DocumentSnapshot>) = fmtUsd(l.sumOf { it.getDouble("amount") ?: 0.0 })
        val month = SimpleDateFormat("yyyy-MM", Locale.US)
        HeroCard {
            Text("Wadarta dakhliga", color = Color.White.copy(alpha = 0.8f))
            Text(sum(list), fontSize = 40.sp, fontWeight = FontWeight.Black, color = Color.White)
            Text("${list.size} lacag oo la ansixiyay", color = Color.White.copy(alpha = 0.8f))
        }
        list.groupBy { month.format(Date(it.getLong("updatedAt") ?: it.getLong("createdAt") ?: 0L)) }
            .toSortedMap(compareByDescending<String> { it })
            .forEach { (m, l) -> Section(m) { Stat("${l.size} lacag", sum(l)) } }
    }
}

@Composable
private fun AdminSettingsTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val labels = linkedMapOf(
        "zaadNumber" to "Zaad number", "zaadName" to "Magaca Zaad ku qoran", "zaadCode" to "Zaad code",
        "edahabNumber" to "eDahab number", "edahabName" to "Magaca eDahab ku qoran", "edahabCode" to "eDahab code",
        "message" to "Fariin dhammaan users-ka (madhan = ma jiro)"
    )
    val text = remember { mutableStateMapOf<String, String>() }
    val switches = remember { mutableStateMapOf<String, Boolean>() }
    var loaded by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try {
            val c = Cloud.db.collection(Cloud.CONFIG).document("app").get().await()
            labels.keys.forEach { text[it] = c.getString(it) ?: Cloud.defaults[it] ?: "" }
            Plan.values().forEach { p -> text["p_${p.key}"] = fmtAmt(c.getDouble("p_${p.key}") ?: p.defPrice) }
            switches["paused"] = c.getString("paused") == "1"
            switches["zaadOn"] = c.getString("zaadOn") != "0"
            switches["edahabOn"] = c.getString("edahabOn") != "0"
            loaded = true
        } catch (e: Exception) {
            info = e.message ?: "Error"
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (info.isNotBlank()) Banner(info, if (info.startsWith("La keydiyay")) PillTone.Good else PillTone.Bad)
        if (!loaded) return@Column
        Section("Beddelayaasha") {
            listOf("paused" to "⛔ Jooji app-ka oo dhan", "zaadOn" to "Zaad daaran", "edahabOn" to "eDahab daaran").forEach { (k, label) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(label)
                    Switch(switches[k] == true, { switches[k] = it })
                }
            }
        }
        Section("Lacag bixinta") {
            labels.forEach { (k, label) ->
                OutlinedTextField(text[k].orEmpty(), { text[k] = it }, label = { Text(label) }, modifier = Modifier.fillMaxWidth())
            }
        }
        Section("Qiimaha") {
            Plan.values().forEach { p ->
                OutlinedTextField(
                    text["p_${p.key}"].orEmpty(), { text["p_${p.key}"] = it },
                    label = { Text("Qiimaha ${p.label} ($)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }
        }
        BigButton("Keydi", {
            val data = HashMap<String, Any>()
            labels.keys.forEach { data[it] = text[it].orEmpty().trim() }
            for (p in Plan.values()) {
                val n = dbl(text["p_${p.key}"].orEmpty())
                if (n == null || n <= 0) { info = "Qiimaha ${p.label} waa khalad"; return@BigButton }
                data["p_${p.key}"] = n
            }
            data["paused"] = if (switches["paused"] == true) "1" else "0"
            data["zaadOn"] = if (switches["zaadOn"] == true) "1" else "0"
            data["edahabOn"] = if (switches["edahabOn"] == true) "1" else "0"
            scope.launch {
                try {
                    Cloud.db.collection(Cloud.CONFIG).document("app").set(data, SetOptions.merge()).await()
                    Cloud.sync(context)
                    info = "La keydiyay ✅"
                } catch (e: Exception) {
                    info = e.message ?: "Error"
                }
            }
        })
    }
}
