package com.xamse.nuge.core

import java.math.BigDecimal
import java.math.RoundingMode

enum class ResponseType { SUCCESS, NO_FUNDS, UNWORK, DAILY_LIMIT, WRONG_PIN, BLOCKED, TRANSIENT, UNKNOWN }

data class ParsedResponse(
    val type: ResponseType,
    val reference: String? = null,
    val usdCents: Long? = null,
    val slsh: Long? = null,
    val balance: String? = null,
    val rate: String? = null,
    val name: String? = null,
    val phone: String? = null,
    val dateTime: String? = null
)

data class Keywords(
    val success: List<String> = emptyList(),
    val noFunds: List<String> = emptyList(),
    val unwork: List<String> = emptyList(),
    val dailyLimit: List<String> = emptyList()
)

object ResponseParser {
    private fun re(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    private val limit = listOf(
        re("xad(ka|kii|kaagii|kaaga)?\\s+(maalin\\w*|maalmeed\\w*).*(gaa?dh|gaar|dhaaf|buux)"),
        re("(gaa?dh|gaar|dhaaf)\\w*.*xad(ka|kii|kaagii|kaaga)?\\s+(maalin|maalmeed)"),

        re("(gaa?dh|gaar|dhaaf)\\w*\\s+xad\\w*.{0,60}maalin\\w*"),
        re("xad\\w*\\s+lacag\\w*.{0,40}maalinl\\w*.{0,20}(gaa?dh|gaar|dhaaf)"),
        re("daily\\s+(transaction\\s+)?limit.*(reach|exceed)"),
        re("(reach|exceed)\\w*.*daily\\s+(transaction\\s+)?limit")
    )
    private val noFunds = listOf(
        re("hadh?aa?g?a?.{0,25}(filan|filn).{0,25}(ma|kuma|kuuguma|kugu ma)\\s*jir"),
        re("hadh?aa?g\\w*.{0,15}(kuguma|kuma|kuuguma)\\s*fil"),
        re("insufficient\\s+(balance|funds)")
    )
    private val unwork = listOf(
        re("ma\\s+sh[ae]q[ea]y?[an]?o\\b"),
        re("ma\\s+shaqeynayo|ma\\s+shaqaynayo"),
        re("lama\\s+taageer"),
        re("not\\s+(supported|registered|active)")
    )
    // Loo-diraha waa laga xannibay dirista/helida: number-ka looma beddelo Unwork, app-ku ma istaago.
    private val blocked = listOf(
        re("xannib\\w*.{0,60}(dir|hel|lacag)"),
        re("(dir|hel|lacag).{0,60}xannib\\w*"),
        re("(blocked|restricted).{0,40}(send|receiv|transact)"),
        re("(send|receiv|transact).{0,40}(blocked|restricted)")
    )
    // Khalad ku meel gaar ah (tusaale Error 546): dib u tijaabi, app-ku ma istaago.
    private val retryable = listOf(
        re("\\b546\\b"),
        re("please\\s+try\\s+(again\\s+)?after\\s+some\\s+time"),
        re("fadlan\\s+(mar\\s+kale|dib\\s+u)\\s+tijaab\\w*.{0,20}(waqti|yar)")
    )
    private val wrongPin = listOf(
        re("\\bpin(-?k[au])?\\b.{0,20}(qalad|khalad|khaldan)"),
        re("(qalad|khalad|wrong|invalid|incorrect).{0,10}\\bpin")
    )
    private val failure = re("laguma|lama\\s+guul|ma\\s+guul|guul\\s*darr|failed|unsuccessful|not\\s+successful|khalad|error")
    private val success = listOf(
        re("(ayaad|waxaad).{0,60}(u\\s+(dirtay|wareejisay)|sarr?if(a|ta)tay)"),
        re("waad\\s+u\\s+(dirtay|wareejisay)"),
        re("(ku|si)\\s+guul\\s*(ah|aystay|aysatay)"),
        re("successful(ly)?")
    )

    private val reference = re("(?:tix(?:raac)?|ref(?:erence)?|transaction\\s*id|txn\\s*id|tx\\s*id)\\s*(?:no|number)?\\s*[:#.\\-]?\\s*([A-Z0-9]*\\d[A-Z0-9]{3,}(?:\\.\\d+)*)")
    private val balanceClause = re("(?:hadh?aa?g\\w*|balance)[^\\d$]{0,30}?((?:\\$|usd|slsh)?\\s*[\\d,]+(?:\\.\\d+)?(?:\\s*(?:usd|slsh|dollar|shilling))?)")
    private const val NUM = "(\\d+(?:,\\d{3})*(?:\\.\\d+)?)"
    private val usd = re("(?:\\$|usd)\\s*$NUM|$NUM\\s*(?:\\$|usd|dollar)")
    private val slsh = re("(?:slsh|sl\\.?sh)\\.?\\s*$NUM|$NUM\\s*(?:slsh|sl\\.?sh|shilling)")
    private val rate = re("(?:exchange\\s*rate|rate|sarifka)\\s*[:=]?\\s*([\\d,]+(?:\\.\\d+)?)")
    private val name = re("(?:u\\s+(?:dirtay|wareejisay)|sarr?iflaha(?=\\s)|sarr?ifle\\s*[:=])\\s+(?!SLSH\\b|USD\\b)([A-Za-z][A-Za-z' ]{2,50}?)\\s*(?=\\(|,|\\.|\\d|$)")
    private val phone = re("(?<!\\d)(?:\\+?252)?(6\\d{8})(?!\\d)")
    private val dateTime = re("\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}(?:\\s+\\d{1,2}:\\d{2}(?::\\d{2})?)?")

    fun parse(raw: String, extra: Keywords = Keywords()): ParsedResponse {
        val text = raw.replace(Regex("\\s+"), " ").trim()
        val lower = text.lowercase()
        fun custom(words: List<String>) = words.any { it.isNotBlank() && lower.contains(it.trim().lowercase()) }
        fun any(list: List<Regex>) = list.any { it.containsMatchIn(text) }

        val type = when {
            text.isEmpty() -> ResponseType.UNKNOWN
            any(limit) || custom(extra.dailyLimit) -> ResponseType.DAILY_LIMIT
            any(noFunds) || custom(extra.noFunds) -> ResponseType.NO_FUNDS

            any(blocked) -> ResponseType.BLOCKED
            any(retryable) -> ResponseType.TRANSIENT
            any(wrongPin) -> ResponseType.WRONG_PIN
            any(unwork) || custom(extra.unwork) -> ResponseType.UNWORK
            failure.containsMatchIn(text) -> ResponseType.UNKNOWN
            any(success) || custom(extra.success) -> ResponseType.SUCCESS
            else -> ResponseType.UNKNOWN
        }

        val balance = balanceClause.find(text)?.groupValues?.get(1)?.trim()?.trimEnd(',', '.')
        val noBalance = balanceClause.replace(text, " ")
        fun Regex.value(s: String) = find(s)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.replace(",", "")

        return ParsedResponse(
            type = type,
            reference = reference.find(text)?.groupValues?.get(1),
            usdCents = usd.value(noBalance)?.toBigDecimalOrNull()?.toCents(),
            slsh = slsh.value(noBalance)?.toLongOrNull(),
            balance = balance,
            rate = rate.value(text),
            name = name.find(text)?.groupValues?.get(1)?.trim(),
            phone = phone.find(text)?.groupValues?.get(1),
            dateTime = dateTime.find(text)?.value
        )
    }

    private fun BigDecimal.toCents(): Long? =
        runCatching { movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact() }.getOrNull()

    fun mismatch(parsed: ParsedResponse, sentPhone: String, sentSlsh: Long): String? = when {
        parsed.phone != null && parsed.phone != sentPhone -> "Number-ka jawaabta (${parsed.phone}) ma aha kii loo diray"
        parsed.slsh != null && parsed.slsh != sentSlsh -> "Lacagta jawaabta (${parsed.slsh}) ma aha tii la diray"
        else -> null
    }
}
