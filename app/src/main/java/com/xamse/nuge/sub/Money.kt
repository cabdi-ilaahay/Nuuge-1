package com.xamse.nuge.sub

import java.util.Locale

private const val NUM = """\d[\d,]*(?:\.\d+)?"""

/** "10.50", "10,50", "1,234.50", "$10.5" -> Double. */
fun parseMoney(raw: String): Double? {
    val x = raw.trim().replace(" ", "").trimEnd(',', '.')
    if (x.isEmpty()) return null
    val lastDot = x.lastIndexOf('.')
    val lastComma = x.lastIndexOf(',')
    val s = when {
        lastDot >= 0 && lastComma >= 0 ->
            if (lastDot > lastComma) x.replace(",", "") else x.replace(".", "").replace(',', '.')
        lastComma >= 0 ->
            if (x.count { it == ',' } == 1 && x.length - lastComma - 1 in 1..2) x.replace(',', '.') else x.replace(",", "")
        lastDot >= 0 ->
            if (x.count { it == '.' } == 1) x else x.replace(".", "")
        else -> x
    }
    val v = s.filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: return null
    return Math.round(v * 100.0) / 100.0
}

fun dbl(raw: String): Double? = raw.trim().replace(',', '.').toDoubleOrNull()

fun dollarsIn(t: String): List<Double> {
    val out = ArrayList<Double>()
    Regex("""\$\s*($NUM)""").findAll(t).forEach { m -> parseMoney(m.groupValues[1])?.let { out.add(it) } }
    Regex("""(?i)($NUM)\s*(?:\$|usd|dollar|doller|doolar)""").findAll(t).forEach { m -> parseMoney(m.groupValues[1])?.let { out.add(it) } }
    return out
}

fun nameKey(t: String): String {
    val n = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFKD).replace(Regex("\\p{M}+"), "")
    return n.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
}

fun compact(t: String) = t.replace(Regex("\\s+"), " ").trim()

fun fmtAmt(v: Double): String =
    if (Math.abs(v - Math.rint(v)) < 0.0005) Math.rint(v).toLong().toString()
    else String.format(Locale.US, "%.2f", v)

fun fmtUsd(v: Double): String = if (v % 1.0 == 0.0) "$" + v.toLong() else "$" + String.format(Locale.US, "%.2f", v)
