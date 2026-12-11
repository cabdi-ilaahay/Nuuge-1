package com.xamse.nuge.core

object Amounts {
    private val pattern = Regex("\\d{1,3}(,\\d{3})+|\\d+")

    /** SLSh waa tiro buuxda oo ka weyn eber. */
    fun parse(text: String): Long? {
        val t = text.trim()
        if (!pattern.matches(t)) return null
        val digits = t.replace(",", "")
        if (digits.length > 12) return null
        return digits.toLong().takeIf { it > 0 }
    }
}

object Ussd {
    private val valid = Regex("[*#][0-9*#]*#")

    fun defaultTemplate(service: Service) = when (service) {
        Service.ZAAD -> "*277*{number}*{amount}#"
        Service.EDAHAB -> "*119*{number}*{amount}#"
    }

    fun templateError(template: String): String? = when {
        template.split("{number}").size != 2 -> "Template-ku waa inuu hal mar leeyahay {number}"
        template.split("{amount}").size != 2 -> "Template-ku waa inuu hal mar leeyahay {amount}"
        !valid.matches(template.replace("{number}", "1").replace("{amount}", "1")) ->
            "Code-ku waa inuu ku bilaabmaa * ama # kuna dhammaadaa #"
        else -> null
    }

    fun build(
        service: Service,
        template: String,
        number: String,
        amount: Long
    ): String {
        require(amount > 0) { "Amount waa inuu ka weyn yahay eber" }
        require(templateError(template) == null) { templateError(template)!! }
        val clean = requireNotNull(PhoneNumbers.normalize(number, service)) { "Number khaldan: $number" }
        // Somtel: 65 waxaa lagu daraa kaliya haddii number-ku aanu horay ugu bilaabmin 65 (weligii laba jeer).
        val target = if (service == Service.EDAHAB && !clean.startsWith("65")) "65$clean" else clean
        return template.replace("{number}", target).replace("{amount}", amount.toString())
    }
}
