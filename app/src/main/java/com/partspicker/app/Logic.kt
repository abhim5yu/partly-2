package com.partspicker.app

import java.math.BigInteger
import java.util.UUID

data class RangeResult(val codes: List<String>? = null, val error: String? = null)

data class BulkResult(val rows: List<Pair<String, String>>, val skipped: Int)

object PartsLogic {
    const val MAX_RANGE_SIZE = 2000

    fun makeId(): String = UUID.randomUUID().toString().replace("-", "").take(14)

    /** One identity rule for part numbers and location codes across inventory paths. */
    fun canonicalKey(value: String): String = value.trim().uppercase().replace(Regex("\\s+"), "")
    fun partKey(value: String): String = canonicalKey(value)
    fun locationKey(value: String): String = canonicalKey(value)

    fun hasAssignment(parts: List<Part>, partNumber: String, location: String, excludingIds: Set<String> = emptySet()): Boolean {
        val pnKey = partKey(partNumber)
        val locKey = locationKey(location)
        return parts.any { it.id !in excludingIds && partKey(it.partNumber) == pnKey && locationKey(it.location) == locKey }
    }

    fun hasDuplicateAssignments(parts: List<Part>): Boolean = parts
        .groupingBy { partKey(it.partNumber) to locationKey(it.location) }
        .eachCount().values.any { it > 1 }

    fun hasLocationPartConflict(parts: List<Part>, partNumber: String, location: String, excludingIds: Set<String> = emptySet()): Boolean {
        val pnKey = partKey(partNumber)
        val locKey = locationKey(location)
        return parts.any { it.id !in excludingIds && locationKey(it.location) == locKey && partKey(it.partNumber) != pnKey }
    }

    private fun incrementTrailingNumber(prefix: String, numStr: String): String {
        val width = numStr.length
        val next = (BigInteger(numStr) + BigInteger.ONE).toString().padStart(width, '0')
        return prefix + next
    }

    private fun decrementTrailingNumber(prefix: String, numStr: String): String? {
        val width = numStr.length
        val current = BigInteger(numStr)
        if (current <= BigInteger.ZERO) return null
        val next = (current - BigInteger.ONE).toString().padStart(width, '0')
        return prefix + next
    }

    fun nextLocationAfter(value: String): String {
        if (value.isEmpty()) return ""

        val withLetter = Regex("^(.*?)(\\d+)([A-Za-z])$").matchEntire(value)
        if (withLetter != null) {
            val prefix = withLetter.groupValues[1]
            val numStr = withLetter.groupValues[2]
            val letter = withLetter.groupValues[3].uppercase()[0]
            return if (letter == 'Z') {
                incrementTrailingNumber(prefix, numStr) + "A"
            } else {
                prefix + numStr + (letter.code + 1).toChar()
            }
        }

        val numericOnly = Regex("^(.*?)(\\d+)$").matchEntire(value)
        if (numericOnly != null) {
            return incrementTrailingNumber(numericOnly.groupValues[1], numericOnly.groupValues[2])
        }
        return ""
    }

    /**
     * Mirror of [nextLocationAfter]: steps a location code back by one.
     * If the trailing number would go below zero, the value is returned unchanged
     * (there's nothing earlier to step back to).
     */
    fun prevLocationBefore(value: String): String {
        if (value.isEmpty()) return ""

        val withLetter = Regex("^(.*?)(\\d+)([A-Za-z])$").matchEntire(value)
        if (withLetter != null) {
            val prefix = withLetter.groupValues[1]
            val numStr = withLetter.groupValues[2]
            val letter = withLetter.groupValues[3].uppercase()[0]
            return if (letter == 'A') {
                val dec = decrementTrailingNumber(prefix, numStr) ?: return value
                dec + "Z"
            } else {
                prefix + numStr + (letter.code - 1).toChar()
            }
        }

        val numericOnly = Regex("^(.*?)(\\d+)$").matchEntire(value)
        if (numericOnly != null) {
            return decrementTrailingNumber(numericOnly.groupValues[1], numericOnly.groupValues[2]) ?: value
        }
        return value
    }

    /**
     * Natural / alphanumeric comparison for location codes, so "13A0101" < "13A0102" <
     * "13A0201" < "13A102" sorts by the numeric value of each digit run rather than as
     * plain text (which would otherwise put "13A102" before "13A0201").
     */
    fun naturalCompare(a: String, b: String): Int {
        val ta = Regex("\\d+|\\D+").findAll(a).map { it.value }.toList()
        val tb = Regex("\\d+|\\D+").findAll(b).map { it.value }.toList()
        val n = minOf(ta.size, tb.size)
        for (i in 0 until n) {
            val x = ta[i]
            val y = tb[i]
            val cmp = if (x[0].isDigit() && y[0].isDigit()) {
                val bx = x.trimStart('0').ifEmpty { "0" }
                val by = y.trimStart('0').ifEmpty { "0" }
                if (bx.length != by.length) bx.length - by.length else bx.compareTo(by)
            } else {
                x.compareTo(y, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return ta.size - tb.size
    }

    val naturalOrder: Comparator<String> = Comparator { a, b -> naturalCompare(a, b) }

    /**
     * Groups a location like "13A0101" under the section "13A" — the leading
     * digits+letter chunk — so the home list can show 13A / 13B / 13C style sections.
     */
    fun sectionKeyOf(location: String): String {
        val up = location.uppercase()
        val m = Regex("^([0-9]*[A-Za-z]+|[0-9]+)").find(up)
        val key = m?.value ?: up
        return if (key.isEmpty()) up else key
    }

    /** Builds display groups from every saved location, independent of its stored group label. */
    fun autoGroupLocations(locations: List<LocationItem>): List<Pair<String, List<LocationItem>>> {
        data class Parsed(val item: LocationItem, val prefix: String, val number: Long, val width: Int, val suffix: String)

        fun suffixesAreConsecutive(values: List<String>): Boolean {
            if (values.size < 2) return false
            val sorted = values.distinct().sortedWith(naturalOrder)
            if (sorted.size < 2) return false
            if (sorted.all { it.length == 1 && it[0].isLetter() }) {
                return sorted.zipWithNext().all { (a, b) -> b[0].code == a[0].code + 1 }
            }
            val matches = sorted.map { Regex("^([A-Z])(\\d+)$").matchEntire(it) }
            if (matches.any { it == null }) return false
            val letter = matches.first()!!.groupValues[1]
            val numbers = matches.map { it!!.groupValues[2].toLongOrNull() ?: return false }
            return matches.all { it!!.groupValues[1] == letter } &&
                numbers.zipWithNext().all { (a, b) -> b == a + 1 }
        }

        val parsed = locations.mapNotNull { item ->
            val compact = item.value.trim().replace(Regex("\\s+"), "").uppercase()
            val match = Regex("^(.*?)(\\d+)([A-Z]\\d*)$").matchEntire(compact) ?: return@mapNotNull null
            val number = match.groupValues[2].toLongOrNull() ?: return@mapNotNull null
            Parsed(item, match.groupValues[1], number, match.groupValues[2].length, match.groupValues[3])
        }
        val used = mutableSetOf<String>()
        val output = mutableListOf<Pair<String, List<LocationItem>>>()

        parsed.groupBy { it.prefix }.toSortedMap().forEach { (prefix, entries) ->
            val byNumber = entries.groupBy { it.number }.toSortedMap()
            val bases = byNumber.map { (number, rows) ->
                val suffixes = rows.map { it.suffix }.distinct().sortedWith(naturalOrder)
                Triple(number, rows, suffixes)
            }
            var index = 0
            while (index < bases.size) {
                var lastIndex = index
                // Consecutive base numbers stay together even when some bases have
                // more suffixes than others (for example E1-E2 beside E1-E3).
                while (lastIndex + 1 < bases.size &&
                    bases[lastIndex + 1].first == bases[lastIndex].first + 1
                ) lastIndex++

                val run = bases.subList(index, lastIndex + 1)
                val members = run.flatMap { it.second }
                    .sortedWith(compareBy(naturalOrder) { it.item.value })
                if (members.isNotEmpty()) {
                    members.forEach { used.add(it.item.id) }
                    val firstBase = run.first()
                    val lastBase = run.last()
                    val firstCode = prefix + firstBase.first.toString().padStart(firstBase.second.first().width, '0')
                    val lastCode = prefix + lastBase.first.toString().padStart(lastBase.second.first().width, '0')
                    val allSuffixes = run.flatMap { it.third }.distinct().sortedWith(naturalOrder)
                    val suffixRange = when {
                        allSuffixes.size == 1 -> allSuffixes.first()
                        suffixesAreConsecutive(allSuffixes) -> "${allSuffixes.first()}-${allSuffixes.last()}"
                        else -> allSuffixes.joinToString(", ")
                    }
                    val baseRange = if (firstBase.first == lastBase.first) firstCode
                        else "$firstCode – $lastCode"
                    output += "$baseRange ($suffixRange)" to members.map { it.item }
                }
                index = lastIndex + 1
            }
        }

        val remaining = locations.filter { it.id !in used }
            .sortedWith(compareBy(naturalOrder) { it.value })
        if (remaining.isNotEmpty()) output += "Other locations" to remaining
        return output.sortedWith { a, b ->
            if (a.first == "Other locations") 1 else if (b.first == "Other locations") -1
            else naturalCompare(a.first, b.first)
        }
    }

    fun computeRangeCodes(start: String, end: String, letterFrom: String, letterTo: String): RangeResult {
        if (start.isEmpty() || end.isEmpty()) return RangeResult(error = "Enter both a start and an end code.")
        if (start.length != end.length) return RangeResult(error = "Start and end codes must be the same length.")

        var firstDiff = -1
        var lastDiff = -1
        for (i in start.indices) {
            if (start[i] != end[i]) {
                if (firstDiff == -1) firstDiff = i
                lastDiff = i
            }
        }
        if (firstDiff == -1) return RangeResult(error = "Start and end codes are identical.")

        val segStart = start.substring(firstDiff, lastDiff + 1)
        val segEnd = end.substring(firstDiff, lastDiff + 1)
        val digits = Regex("^\\d+$")
        if (!digits.matches(segStart) || !digits.matches(segEnd)) {
            return RangeResult(error = "The part that differs must be numbers, e.g. 01 to 14.")
        }

        val numStart = segStart.toLongOrNull()
        val numEnd = segEnd.toLongOrNull()
        if (numStart == null || numEnd == null) return RangeResult(error = "Those numbers are too large.")
        val width = segStart.length
        if (numEnd < numStart) return RangeResult(error = "The end code's number must be the same or higher than the start.")

        val prefix = start.substring(0, firstDiff)
        val suffix = start.substring(lastDiff + 1)

        val hasFrom = letterFrom.isNotEmpty()
        val hasTo = letterTo.isNotEmpty()
        if (hasFrom != hasTo) return RangeResult(error = "Enter both letter boxes, or leave both blank.")

        var letters: List<Char>? = null
        if (hasFrom && hasTo) {
            val from = letterFrom.trim().uppercase()
            val to = letterTo.trim().uppercase()
            val letterOnly = Regex("^[A-Z]$")
            val numbered = Regex("^([A-Z])(\\d{1,3})$")
            when {
                letterOnly.matches(from) && letterOnly.matches(to) -> {
                    val c1 = from[0]
                    val c2 = to[0]
                    if (c2 < c1) return RangeResult(error = "The end letter must come at or after the start letter.")
                    letters = (c1..c2).map { it.toString() }.let { values ->
                        // Preserve the existing letter-range generation path below.
                        values.map { it[0] }
                    }
                }
                numbered.matches(from) && numbered.matches(to) -> {
                    val m1 = numbered.matchEntire(from)!!
                    val m2 = numbered.matchEntire(to)!!
                    if (m1.groupValues[1] != m2.groupValues[1]) {
                        return RangeResult(error = "Numbered suffixes must use the same letter (e.g. E1 to E3).")
                    }
                    val n1 = m1.groupValues[2].toInt()
                    val n2 = m2.groupValues[2].toInt()
                    if (n2 < n1) return RangeResult(error = "The end suffix number must be at or after the start.")
                    val suffixes = (n1..n2).map { m1.groupValues[1] + it.toString().padStart(m1.groupValues[2].length, '0') }
                    val numericCount = numEnd - numStart + 1
                    if (numericCount * suffixes.size > MAX_RANGE_SIZE) {
                        return RangeResult(error = "That range is too large — max $MAX_RANGE_SIZE locations at a time.")
                    }
                    val codes = ArrayList<String>()
                    var n = numStart
                    while (n <= numEnd) {
                        val base = prefix + n.toString().padStart(width, '0') + suffix
                        suffixes.forEach { codes.add(base + it) }
                        n++
                    }
                    return RangeResult(codes = codes)
                }
                else -> return RangeResult(error = "Use A to Z, or numbered suffixes such as E1 to E3.")
            }
        }

        val numericCount = numEnd - numStart + 1
        val totalCount = if (letters != null) numericCount * letters.size else numericCount
        if (totalCount > MAX_RANGE_SIZE) {
            return RangeResult(error = "That range is $totalCount locations — max $MAX_RANGE_SIZE at a time. Narrow it down.")
        }

        val codes = ArrayList<String>()
        var n = numStart
        while (n <= numEnd) {
            val base = prefix + n.toString().padStart(width, '0') + suffix
            if (letters != null) {
                letters.forEach { codes.add(base + it) }
            } else {
                codes.add(base)
            }
            n++
        }
        return RangeResult(codes = codes)
    }

    fun parseBulkModelLines(text: String): BulkResult {
        val rx = Regex("^([A-Za-z0-9]+)[\\s,\\-:]+(.+)$")
        val rows = ArrayList<Pair<String, String>>()
        var skipped = 0
        text.split(Regex("\\r?\\n")).forEach { line ->
            val t = line.trim()
            if (t.isEmpty()) return@forEach
            val m = rx.find(t)
            if (m == null) {
                skipped++
                return@forEach
            }
            val code = m.groupValues[1].trim()
            val model = m.groupValues[2].trim()
            if (code.isEmpty() || model.isEmpty()) {
                skipped++
                return@forEach
            }
            rows.add(code to model)
        }
        return BulkResult(rows, skipped)
    }

    fun modelFor(partNumber: String, codes: List<ModelCode>): String {
        if (partNumber.isEmpty()) return ""
        val pn = partNumber.uppercase()
        var best: ModelCode? = null
        for (m in codes) {
            val code = m.code.uppercase()
            if (code.isNotEmpty() && pn.contains(code)) {
                if (best == null || code.length > best.code.length) best = m
            }
        }
        return best?.model ?: ""
    }

    fun findDuplicates(
        parts: List<Part>,
        ignored: List<String>,
        includeIgnored: Boolean = false
    ): List<DuplicateGroup> {
        val ignoredKeys = ignored.map { partKey(it) }.toSet()
        return parts.groupBy { partKey(it.partNumber) }
            .mapNotNull { (key, entries) ->
                val locs = entries.distinctBy { locationKey(it.location) }.map { it.location }
                if (locs.size > 1 && (includeIgnored || key !in ignoredKeys)) {
                    DuplicateGroup(entries.first().partNumber, locs)
                } else null
            }
    }
}
