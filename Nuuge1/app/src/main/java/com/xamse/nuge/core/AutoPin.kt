package com.xamse.nuge.core

object AutoPin {
    private val prompt = Regex("\\bpin(-?k\\w*)?\\b|sirta|sir\\s*ah", RegexOption.IGNORE_CASE)

    /**
     * Qaar shirkadaha marka hore waxay soo bandhigaan daaqad sarifka/rate-ka
     * sheegaysa oo leh "9 Next" (tusaale: BEDDEL MONEY EXCHANGE), kuwaasoo
     * aan weli ahayn mid PIN weydiinaysa. Waa daaqad input leh, aan ahayn
     * natiijo, aan ahayn mid PIN ah, kana hadlaysa transaction-kan.
     */
    private val menu = Regex("\\b9\\b.{0,15}next|\\bnext\\b.{0,15}\\b9\\b|exchange\\s*rate|fadlan\\s*geli", RegexOption.IGNORE_CASE)

    fun isMenuPrompt(text: String, phone: String, slsh: Long): Boolean {
        if (prompt.containsMatchIn(text)) return false // waa daaqad PIN ah, ma aha menu
        if (!menu.containsMatchIn(text)) return false
        val parsed = ResponseParser.parse(text)
        if (parsed.type != ResponseType.UNKNOWN) return false
        // Fiiro gaar ah: daaqaddan "Rate"/"Amount" waxay sheegtaa lacagta sarifka
        // (tusaale) ee aan ahayn tan dhab ah ee la diray, sidaas darteed slsh-ka
        // halkan lagama hubiyo (si kale mismatch been ah ayuu soo celin lahaa).
        // Number-ka haddii uu sheegayo mid kale (dialog kale) ayaa la iska daayaa.
        return parsed.phone == null || parsed.phone == phone
    }

    /**
     * Daaqad OK/Cancel ah oo aan input lahayn, kana hadlaysa number-kan iyo lacagtan,
     * oo aan weli natiijo ahayn: OK ayaa la riixaa. Wax kale lama riixo.
     */
    fun shouldConfirm(text: String, phone: String, slsh: Long): Boolean {
        val parsed = ResponseParser.parse(text)
        if (parsed.type != ResponseType.UNKNOWN || ResponseParser.mismatch(parsed, phone, slsh) != null) return false
        return text.contains(phone) && text.replace(",", "").contains(slsh.toString())
    }

    fun validPin(pin: String) = pin.length in 4..8 && pin.all { it in '0'..'9' }

    /**
     * PIN waxaa la geliyaa oo keliya daaqad PIN weydiinaysa, oo aan ahayn natiijo
     * ama "PIN khaldan", kana hadlaysa number iyo lacag kale.
     */
    fun shouldEnter(text: String, phone: String, slsh: Long): Boolean {
        if (!prompt.containsMatchIn(text)) return false
        val parsed = ResponseParser.parse(text)
        return parsed.type == ResponseType.UNKNOWN && ResponseParser.mismatch(parsed, phone, slsh) == null
    }

    /**
     * Habka Nuuge1: 9 Next si ula kac ah ayaa loo dhaafaa.
     * Daaqadda koowaad ee input leh (xitaa haddii ay ku qoran tahay "9 Next"
     * ama exchange rate) waxaa si toos ah loogu geliyaa PIN-ka, kadibna Send.
     * Daaqadaha natiijada/PIN khaldan ama number kale waa la iska dhaafaa.
     */
    fun shouldEnterAny(text: String, phone: String): Boolean {
        val parsed = ResponseParser.parse(text)
        return parsed.type == ResponseType.UNKNOWN && (parsed.phone == null || parsed.phone == phone)
    }
}
