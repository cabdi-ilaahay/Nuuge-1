package com.xamse.nuge.core

data class BulkResult(val added: List<String>, val duplicates: List<String>, val invalid: List<String>)

object PhoneNumbers {
    private val separators = Regex("[\\n\\r,;|]+")
    private val noise = Regex("[\\s\\-().]")

    /** Waxay soo celisaa number nadiif ah, ama null haddii uu khaldan yahay. */
    fun normalize(raw: String, service: Service): String? {
        var n = raw.replace(noise, "")
        if (n.startsWith("+")) n = n.drop(1)
        if (n.startsWith("00252")) n = n.drop(5)
        else if (n.startsWith("252") && n.length > 9) n = n.drop(3)
        if (n.startsWith("0") && n.length == 10) n = n.drop(1)
        // Haddii number-ka la soo paste-gareeyay prefix-ka 65 oo hore loogu daray.
        if (service == Service.EDAHAB && n.length == 11 && n.startsWith("6565")) n = n.drop(2)
        if (n.isEmpty() || !n.all { it in '0'..'9' }) return null
        if (n.length == 9 && n.startsWith("6")) return n
        // Somtel: number 7 god ah waxaa lagu daraa 65.
        if (service == Service.EDAHAB && n.length == 7) return "65$n"
        return null
    }

    fun parseBulk(text: String, service: Service, existing: Set<String>): BulkResult {
        val seen = HashSet(existing)
        val added = ArrayList<String>()
        val duplicates = ArrayList<String>()
        val invalid = ArrayList<String>()

        fun accept(n: String) {
            if (seen.add(n)) added.add(n) else duplicates.add(n)
        }

        for (segment in text.split(separators)) {
            val s = segment.trim()
            if (s.isEmpty()) continue
            val whole = normalize(s, service)
            if (whole != null) {
                accept(whole)
                continue
            }
            // Dhowr number oo hal sadar space ku kala qoran.
            val parts = s.split(Regex("\\s+")).map { it to normalize(it, service) }
            if (parts.size > 1 && parts.all { it.second != null }) parts.forEach { accept(it.second!!) }
            else invalid.add(s)
        }
        return BulkResult(added, duplicates, invalid)
    }
}
