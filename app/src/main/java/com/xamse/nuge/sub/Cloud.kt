package com.xamse.nuge.sub

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.core.content.pm.PackageInfoCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/**
 * Firebase: users, payments, config. PIN-yada USSD iyo xogta dirista MARNA lama diro server-ka.
 * Akoonka user-ka: ID 4-digit ah + PIN 4-digit ah (app-ku isagu ayaa sameeya, Google looma baahna).
 * Haddii google-services.json la'aan la build-garaysto, subscription waa dansan yahay (app-ku wuu shaqeeyaa).
 */
object Cloud {
    /** Admin-ka waxaa lagu sameeyaa Firebase Console > Authentication > Add user (email + password). */
    const val ADMIN_EMAIL = "admin@nuuge1.app"
    const val EMAIL_DOMAIN = "nuuge1.app"
    const val USERS = "nuuge_users"
    const val PAYMENTS = "nuuge_payments"
    const val CONFIG = "nuuge_config"

    fun configured(c: Context): Boolean = FirebaseApp.getApps(c.applicationContext).isNotEmpty()

    val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    fun cache(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences("cloud", Context.MODE_PRIVATE)

    // ---------- Akoonka ----------
    fun emailFor(id: String) = "u$id@$EMAIL_DOMAIN"
    fun passwordFor(pin: String) = "nuuge$pin"

    fun isAdmin(c: Context): Boolean =
        configured(c) && auth.currentUser?.email?.lowercase(Locale.ROOT) == ADMIN_EMAIL

    fun signedIn(c: Context): Boolean {
        if (!configured(c)) return false
        val u = auth.currentUser ?: return false
        // Akoonnada Google-ka ee hore waa la ogolaan maayo, ID + PIN ayaa loo baahan yahay.
        if (u.email?.endsWith("@$EMAIL_DOMAIN") != true) return false
        return cache(c).getString("profileUid", null) == u.uid
    }

    fun myId(c: Context): String = cache(c).getString("myId", null) ?: ""
    fun myPin(c: Context): String = cache(c).getString("myPin", null) ?: ""

    fun versionCode(c: Context): Long =
        PackageInfoCompat.getLongVersionCode(c.packageManager.getPackageInfo(c.packageName, 0))

    private fun newProfile(c: Context, id: String, pin: String): Map<String, Any> = mapOf(
        "id" to id, "pin" to pin, "appVersion" to versionCode(c),
        "createdAt" to System.currentTimeMillis(), "lastSeen" to FieldValue.serverTimestamp()
    )

    private fun remember(c: Context, uid: String, id: String, pin: String) {
        cache(c).edit().putString("profileUid", uid).putString("myId", id).putString("myPin", pin).apply()
    }

    /** Akoon cusub: app-ku ID + PIN ayuu is-sameeyaa. Wuxuu soo celiyaa (ID, PIN). */
    suspend fun register(c: Context): Pair<String, String> {
        val app = c.applicationContext
        val pin = String.format(Locale.US, "%04d", Random.nextInt(0, 10000))
        var last: Exception? = null
        for (attempt in 0 until 40) {
            // 4-digit ayaa la isku dayaa; haddii ay buuxsamaan (9000), 5-digit.
            val id = if (attempt < 30) Random.nextInt(1000, 10000).toString() else Random.nextInt(10000, 100000).toString()
            try {
                val res = auth.createUserWithEmailAndPassword(emailFor(id), passwordFor(pin)).await()
                val uid = res.user?.uid ?: throw IllegalStateException("Akoon lama sameyn")
                db.collection(USERS).document(uid).set(newProfile(app, id, pin)).await()
                remember(app, uid, id, pin)
                return id to pin
            } catch (e: FirebaseAuthUserCollisionException) {
                last = e
            }
        }
        throw last ?: IllegalStateException("ID lama helin, mar kale isku day")
    }

    /** Ku noqo akoon hore: ID + PIN. */
    suspend fun login(c: Context, id: String, pin: String) {
        val app = c.applicationContext
        val res = auth.signInWithEmailAndPassword(emailFor(id), passwordFor(pin)).await()
        val uid = res.user?.uid ?: throw IllegalStateException("Login wuu fashilmay")
        val ref = db.collection(USERS).document(uid)
        val d = ref.get().await()
        if (!d.exists()) ref.set(newProfile(app, id, pin)).await()
        remember(app, uid, id, pin)
    }

    /** Admin (qarsoon): email go'an + password. */
    suspend fun adminLogin(c: Context, password: String) {
        val res = auth.signInWithEmailAndPassword(ADMIN_EMAIL, password).await()
        val uid = res.user?.uid ?: throw IllegalStateException("Login wuu fashilmay")
        cache(c).edit().putString("profileUid", uid).apply()
    }

    fun errorText(e: Throwable): String = when (e) {
        is FirebaseAuthInvalidUserException, is FirebaseAuthInvalidCredentialsException -> "ID ama PIN waa khalad."
        is FirebaseTooManyRequestsException -> "Isku day badan. Sug dhowr daqiiqo kadibna mar kale isku day."
        is FirebaseNetworkException -> "Internet ma jiro. Hubi xiriirkaaga."
        else -> e.message ?: "Khalad aan la aqoonin"
    }

    // ---------- Xaaladda subscription ----------
    fun blocked(c: Context) = cache(c).getBoolean("blocked", false)
    fun free(c: Context) = cache(c).getBoolean("free", false)
    fun subUntil(c: Context) = cache(c).getLong("subUntil", 0L)
    fun subFrom(c: Context) = cache(c).getLong("subFrom", 0L)
    fun paused(c: Context) = setting(c, "paused") == "1"

    /**
     * Waqtiga hadda, oo ku saleysan server-ka: haddii user-ku saacadda telefoonka beddelo,
     * subscription-ka lama dheerayn karo. Dib u bilaabista kadib wuxuu isticmaalaa farqiga la keydiyay.
     */
    fun now(c: Context): Long {
        val p = cache(c)
        val server = p.getLong("anchorServer", 0L)
        if (server == 0L) return System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        val anchorElapsed = p.getLong("anchorElapsed", 0L)
        if (elapsed >= anchorElapsed) return server + (elapsed - anchorElapsed)
        return System.currentTimeMillis() + (server - p.getLong("anchorWall", server))
    }

    private fun anchor(c: Context, serverMs: Long) {
        cache(c).edit().putLong("anchorServer", serverMs)
            .putLong("anchorElapsed", SystemClock.elapsedRealtime())
            .putLong("anchorWall", System.currentTimeMillis()).apply()
    }

    fun remainingMs(c: Context): Long = SubClock.remaining(subUntil(c), now(c))

    fun fraction(c: Context): Float = SubClock.fraction(subFrom(c), subUntil(c), now(c))

    /**
     * Ma u furan yahay isticmaalka (START)? Waxaa xidha oo kaliya: admin-ka oo xiray/joojiyay,
     * ama waqtiga subscription-ka oo dhab ahaan dhammaaday. Internet la'aan waqtiga lama gooyo.
     */
    fun access(c: Context): Boolean {
        if (!configured(c)) return true
        if (auth.currentUser == null) return false
        if (isAdmin(c)) return true
        if (blocked(c) || paused(c)) return false
        return free(c) || subUntil(c) > now(c)
    }

    fun denyReason(c: Context): String = when {
        paused(c) -> setting(c, "message").ifBlank { "App-ka si ku meel gaar ah ayaa loo joojiyay." }
        blocked(c) -> "Account-kaaga waa la xiray. La xiriir admin-ka."
        else -> "Subscription-kaagu wuu dhammaaday. Cusboonaysii si aad u sii wadato."
    }

    fun statusText(c: Context): String = when {
        isAdmin(c) -> "Admin"
        free(c) -> "Account-kaagu waa BILAASH."
        remainingMs(c) > 0L -> "Hadhay: " + SubClock.label(remainingMs(c))
        else -> "Subscription ma lihid."
    }

    fun endText(c: Context): String =
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(subUntil(c)))

    fun price(c: Context, plan: Plan): Double =
        cache(c).getString("p_${plan.key}", null)?.toDoubleOrNull() ?: plan.defPrice

    fun setting(c: Context, key: String): String = cache(c).getString(key, null) ?: defaults[key] ?: ""

    val defaults = mapOf(
        "zaadCode" to "*883*{NUMBER}*{AMOUNT}#", "zaadNumber" to "418690", "zaadName" to "",
        "edahabCode" to "*113*{NUMBER}*{AMOUNT}#", "edahabNumber" to "705612", "edahabName" to "",
        "message" to "", "paused" to "0", "zaadOn" to "1", "edahabOn" to "1"
    )

    /** Ku keydi xogta user-ka (subscription, block, free) cache-ka. */
    private fun applyUser(app: Context, d: DocumentSnapshot) {
        cache(app).edit()
            .putBoolean("blocked", d.getBoolean("blocked") ?: false)
            .putBoolean("free", d.getBoolean("free") ?: false)
            .putLong("subUntil", d.getLong("subUntil") ?: 0L)
            .putLong("subFrom", d.getLong("subFrom") ?: 0L)
            .putLong("lastSync", System.currentTimeMillis()).apply()
    }

    /**
     * Dhagayso xogta user-ka: marka admin-ku approve gareeyo, subscription-ku isla markiiba
     * ayuu furmaa (la'aanteed sug/refresh). Wuxuu soo celiyaa registration-ka si loo joojiyo.
     */
    fun listenMe(c: Context, onChange: () -> Unit): ListenerRegistration? {
        if (!configured(c)) return null
        val u = auth.currentUser ?: return null
        if (isAdmin(c)) return null
        val app = c.applicationContext
        return db.collection(USERS).document(u.uid).addSnapshotListener { d, _ ->
            if (d != null && d.exists() && !d.metadata.isFromCache) {
                applyUser(app, d)
                onChange()
            }
        }
    }

    /** Soo qaado config + xaaladda user-ka. done(true) = server-ka waa la gaaray. */
    fun sync(c: Context, done: (Boolean) -> Unit = {}) {
        if (!configured(c)) return done(false)
        val u = auth.currentUser ?: return done(false)
        val app = c.applicationContext
        val user = db.collection(USERS).document(u.uid)
        db.collection(CONFIG).document("app").get(Source.SERVER).addOnSuccessListener { cfg ->
            val e = cache(app).edit()
            defaults.keys.forEach { k -> val v = cfg.getString(k); if (v != null) e.putString(k, v) else e.remove(k) }
            Plan.values().forEach { p ->
                val v = cfg.getDouble("p_${p.key}")
                if (v != null) e.putString("p_${p.key}", v.toString()) else e.remove("p_${p.key}")
            }
            e.apply()
            if (isAdmin(app)) {
                cache(app).edit().putLong("lastSync", System.currentTimeMillis()).apply()
                done(true)
                return@addOnSuccessListener
            }
            user.get(Source.SERVER).addOnSuccessListener { d ->
                if (!d.exists()) {
                    cache(app).edit().remove("profileUid").apply()
                    done(true)
                    return@addOnSuccessListener
                }
                applyUser(app, d)
                user.set(
                    mapOf("appVersion" to versionCode(app), "lastSeen" to FieldValue.serverTimestamp()),
                    SetOptions.merge()
                ).addOnCompleteListener {
                    // Waqtiga server-ka (lastSeen) ayaa la akhriyaa si saacadda telefoonka looga ilaaliyo.
                    user.get(Source.SERVER).addOnSuccessListener { d2 ->
                        d2.getTimestamp("lastSeen")?.let { anchor(app, it.toDate().time) }
                        done(true)
                    }.addOnFailureListener { done(true) }
                }
            }.addOnFailureListener { done(false) }
        }.addOnFailureListener { done(false) }
    }

    fun signOut(c: Context) {
        if (configured(c)) auth.signOut()
        cache(c).edit().remove("profileUid").remove("blocked").remove("free").remove("subUntil")
            .remove("subFrom").remove("lastSync").remove("myId").remove("myPin")
            .remove("anchorServer").remove("anchorElapsed").remove("anchorWall").apply()
    }

    /** Beeraha subscription-ka ee cusub marka admin-ku ku daro waqti (approve ama gacan). */
    fun extendFields(user: DocumentSnapshot, plan: Plan, now: Long): Map<String, Any> {
        val until = user.getLong("subUntil") ?: 0L
        val from = user.getLong("subFrom") ?: 0L
        return mapOf(
            "subUntil" to SubClock.extend(until, now, plan.ms),
            "subFrom" to SubClock.newFrom(until, from, now)
        )
    }
}
