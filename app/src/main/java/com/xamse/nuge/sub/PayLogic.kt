package com.xamse.nuge.sub

/** Xaqiijinta fariinta lacag bixinta (Android kuma xirna). */
object PayLogic {
    private val failWords = Regex("""(?i)unsuccess|fail|fashil|ma guulaysan|cancel|insufficient|kuguma filna|kuma filna|khalad|qalad|wrong|incorrect|invalid|error|problem|denied|reject""")

    fun dial(template: String, number: String, amount: Double): String =
        template.replace("{NUMBER}", number.filter { it.isDigit() }).replace("{AMOUNT}", fmtAmt(amount))

    /** "ok" = lacagtii iyo qofkii saxda ahaa; "fail" = cilad; "wait" = lama garan. */
    fun judge(text: String, amount: Double, number: String, name: String): String {
        val t = compact(text)
        if (failWords.containsMatchIn(t)) return "fail"
        val amountOk = dollarsIn(t).any { Math.abs(it - amount) < 0.001 }
        val num = number.filter { it.isDigit() }
        val numberOk = num.length >= 4 && Regex("(?<!\\d)" + num + "(?!\\d)").containsMatchIn(t)
        val nm = nameKey(name)
        val nameOk = nm.length >= 3 && nameKey(t).contains(nm)
        return if (amountOk && (numberOk || nameOk)) "ok" else "wait"
    }

    /** true = dialog-ka PIN-ka wuxuu muujinayaa lacag ka duwan tii la rabay. */
    fun wrongAmount(prompt: String, amount: Double): Boolean {
        val shown = dollarsIn(prompt)
        return shown.isNotEmpty() && shown.none { Math.abs(it - amount) < 0.001 }
    }
}

/** Dhageysiga jawaabta USSD inta lacagta la bixinayo (qofka ayaa PIN-ka geliya). */
object PayWatch {
    @Volatile var amount = 0.0
    @Volatile var listener: ((String, Boolean) -> Unit)? = null
}
