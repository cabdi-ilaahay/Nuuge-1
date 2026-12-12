package com.xamse.nuge.sub

/** Subscription: laba qorshe oo kaliya, Maalin iyo Usbuuc. */
enum class Plan(val key: String, val label: String, val ms: Long, val defPrice: Double, val note: String) {
    DAY("day", "Maalin", 24 * 3600_000L, 1.0, "Maalinta aad joogto"),
    WEEK("week", "Usbuuc", 7 * 24 * 3600_000L, 4.99, "7 maalmood · Khamiis iyo Jimce waa FREE");

    companion object {
        fun of(key: String?): Plan? = values().firstOrNull { it.key == key }
    }
}
