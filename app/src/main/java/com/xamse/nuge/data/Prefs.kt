package com.xamse.nuge.data

import android.content.Context
import com.xamse.nuge.core.Amounts
import com.xamse.nuge.core.Keywords
import com.xamse.nuge.core.MenuOption
import com.xamse.nuge.core.Raise
import com.xamse.nuge.core.Service
import com.xamse.nuge.core.Ussd
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class RunState { STOPPED, RUNNING, PAUSED }

data class ServiceConfig(
    val template: String,
    val formatConfirmed: Boolean = false,
    val amount: String = "10000",
    val raiseEnabled: Boolean = true,
    val raiseMax: String = "100000",
    val menuOption: MenuOption = MenuOption.OPTION_1,
    val simId: Int = -1,
    val autoActive: Boolean = false,
    val state: RunState = RunState.STOPPED,
    val stopMinutes: Int = -1,
    val stopAt: Long = 0,
    val limitAt: Long = 0,
    val limitText: String = "",
    val successWords: String = "",
    val noFundsWords: String = "",
    val unworkWords: String = "",
    val limitWords: String = ""
) {
    val raiseCap: Long
        get() = Amounts.parse(raiseMax)?.let(Raise::clampMax) ?: Raise.DEFAULT_MAX

    val keywords: Keywords
        get() {
            fun split(s: String) = s.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }
            return Keywords(split(successWords), split(noFundsWords), split(unworkWords), split(limitWords))
        }
}

data class AppConfig(val notifications: Boolean = true, val sound: Boolean = true)

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("nuge", Context.MODE_PRIVATE)
    private val services = Service.values().associateWith { MutableStateFlow(load(it)) }
    private val appState = MutableStateFlow(
        AppConfig(sp.getBoolean("notifications", true), sp.getBoolean("sound", true))
    )
    val app: StateFlow<AppConfig> get() = appState

    fun config(service: Service): StateFlow<ServiceConfig> = services.getValue(service)

    @Synchronized
    fun update(service: Service, change: (ServiceConfig) -> ServiceConfig) {
        val flow = services.getValue(service)
        val c = change(flow.value)
        val k = service.name
        sp.edit()
            .putString("$k.template", c.template)
            .putBoolean("$k.confirmed", c.formatConfirmed)
            .putString("$k.amount", c.amount)
            .putBoolean("$k.raise", c.raiseEnabled)
            .putString("$k.raiseMax", c.raiseMax)
            .putString("$k.menuOption", c.menuOption.name)
            .putInt("$k.sim", c.simId)
            .putBoolean("$k.auto", c.autoActive)
            .putString("$k.state", c.state.name)
            .putInt("$k.stopMinutes", c.stopMinutes)
            .putLong("$k.stopAt", c.stopAt)
            .putLong("$k.limitAt", c.limitAt)
            .putString("$k.limitText", c.limitText)
            .putString("$k.wSuccess", c.successWords)
            .putString("$k.wNoFunds", c.noFundsWords)
            .putString("$k.wUnwork", c.unworkWords)
            .putString("$k.wLimit", c.limitWords)
            .apply()
        flow.value = c
    }

    fun updateApp(c: AppConfig) {
        sp.edit().putBoolean("notifications", c.notifications).putBoolean("sound", c.sound).apply()
        appState.value = c
    }

    private fun load(service: Service): ServiceConfig {
        val k = service.name
        fun str(key: String, default: String = "") = sp.getString("$k.$key", default) ?: default
        return ServiceConfig(
            template = str("template", Ussd.defaultTemplate(service)),
            formatConfirmed = sp.getBoolean("$k.confirmed", false),
            amount = str("amount", "10000"),
            raiseEnabled = sp.getBoolean("$k.raise", true),
            raiseMax = str("raiseMax", "100000"),
            menuOption = runCatching { MenuOption.valueOf(str("menuOption", MenuOption.OPTION_1.name)) }
                .getOrDefault(MenuOption.OPTION_1),
            simId = sp.getInt("$k.sim", -1),
            autoActive = sp.getBoolean("$k.auto", false),
            state = RunState.valueOf(str("state", RunState.STOPPED.name)),
            stopMinutes = sp.getInt("$k.stopMinutes", -1),
            stopAt = sp.getLong("$k.stopAt", 0),
            limitAt = sp.getLong("$k.limitAt", 0),
            limitText = str("limitText"),
            successWords = str("wSuccess"),
            noFundsWords = str("wNoFunds"),
            unworkWords = str("wUnwork"),
            limitWords = str("wLimit")
        )
    }
}
