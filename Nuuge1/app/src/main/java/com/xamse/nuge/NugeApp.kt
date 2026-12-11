package com.xamse.nuge

import android.app.Application
import com.xamse.nuge.core.Service
import com.xamse.nuge.data.NugeDb
import com.xamse.nuge.data.PinStore
import com.xamse.nuge.data.Prefs
import com.xamse.nuge.data.Repository
import com.xamse.nuge.phone.AutoRunner
import com.xamse.nuge.phone.Notifier
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class NugeApp : Application() {
    private val errors = CoroutineExceptionHandler { _, e ->
        notifier.event("Khalad app/database", e.message ?: "Fur Nuuge1 oo hubi transaction-kii u dambeeyay.")
    }
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + errors)
    lateinit var notifier: Notifier
        private set
    lateinit var repository: Repository
        private set
    lateinit var auto: AutoRunner
        private set
    lateinit var pins: PinStore
        private set

    override fun onCreate() {
        super.onCreate()
        val prefs = Prefs(this)
        notifier = Notifier(this, prefs)
        repository = Repository(NugeDb.create(this), prefs, notifier)
        auto = AutoRunner(this, repository, scope)
        pins = PinStore(this)
        // Haddii process-ka la dilay isaga oo otomaatig ah, user-ka u sheeg.
        Service.values().filter { prefs.config(it).value.autoActive }.forEach { s ->
            prefs.update(s) { it.copy(autoActive = false) }
            repository.stop(s, "Android ayaa joojiyay hawsha. Hubi transaction-kii u dambeeyay.")
        }
        repository.enforceStopTimes()
    }
}
