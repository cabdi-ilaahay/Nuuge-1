package com.xamse.nuge.core

object AutoPin {
    private val prompt = Regex("\\bpin(-?k\\w*)?\\b|sirta|sir\\s*ah", RegexOption.IGNORE_CASE)

    private val menu = Regex("\\b9\\b.{0,15}next|\\bnext\\b.{0,15}\\b9\\b|exchange\\s*rate|fadlan\\s*geli", RegexOption.IGNORE_CASE)

    fun isMenuPrompt(text: String, phone: String, slsh: Long): Boolean {
        if (prompt.containsMatchIn(text)) return false
        if (!menu.containsMatchIn(text)) return false
        val parsed = ResponseParser.parse(text)
        if (parsed.type != ResponseType.UNKNOWN) return false

        return parsed.phone == null || parsed.phone == phone
    }

    fun shouldConfirm(text: String, phone: String, slsh: Long): Boolean {
        val parsed = ResponseParser.parse(text)
        if (parsed.type != ResponseType.UNKNOWN || ResponseParser.mismatch(parsed, phone, slsh) != null) return false
        return text.contains(phone) && text.replace(",", "").contains(slsh.toString())
    }

    fun validPin(pin: String) = pin.length in 4..8 && pin.all { it in '0'..'9' }

    fun shouldEnter(text: String, phone: String, slsh: Long): Boolean {
        if (!prompt.containsMatchIn(text)) return false
        val parsed = ResponseParser.parse(text)
        return parsed.type == ResponseType.UNKNOWN && ResponseParser.mismatch(parsed, phone, slsh) == null
    }

    fun shouldEnterAny(text: String, phone: String): Boolean {
        val parsed = ResponseParser.parse(text)
        return parsed.type == ResponseType.UNKNOWN && (parsed.phone == null || parsed.phone == phone)
    }
}
