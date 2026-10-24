package com.yeoncompany.fridgealert

import java.util.Calendar
import java.util.Locale

// 포장지 사진의 OCR 글자에서 소비기한 날짜를 찾는다.
// 영수증과 달리 미래 날짜가 정답이고, 제조일이 같이 찍혀 있는 경우가 많다.
object ExpiryDateParser {
    // 소비기한 표시: 한국어 · 영어(미국·인도) · 스페인어(멕시코) · 포르투갈어(브라질)
    private val KEYWORDS = listOf(
        "소비기한", "유통기한", "품질유지", "까지",
        "EXP", "USE BY", "BEST BY", "BEST BEFORE", "BB", "SELL BY", "EXPIRY",
        "CAD", "CADUCIDAD", "CONSUMIR ANTES", "CONSUMO PREF", "VENCE", "FECHA DE CAD",
        "VAL", "VALIDADE", "VENC", "VENCIMENTO", "CONSUMIR ATÉ", "CONSUMIR ATE"
    )
    private val MAKE_KEYWORDS = listOf("제조", "MFG", "MFD", "PKD", "PACKED", "PROD", "FAB", "ELAB", "FABRICAÇÃO", "FABRICACAO")

    private val FULL = Regex("""(20\d{2})\s*[-/.년]\s*(\d{1,2})\s*[-/.월]\s*(\d{1,2})""")
    private val SHORT = Regex("""(?<!\d)(\d{2})\s*[-/.]\s*(\d{1,2})\s*[-/.]\s*(\d{1,2})(?!\d)""")
    // 20261103, 261103 처럼 붙여 쓴 날짜 (키워드가 있는 줄에서만 인정)
    private val COMPACT = Regex("""(?<!\d)(20)?(\d{2})(\d{2})(\d{2})(?!\d)""")

    // 일/월/년 순서인 숫자 날짜(24/10/26)
    private val DMY = Regex("""(?<!\d)(\d{1,2})\s*[-/.]\s*(\d{1,2})\s*[-/.]\s*(20\d{2}|\d{2})(?!\d)""")
    // 월/년만 있는 날짜(EXP 12/2026, VAL 12/26) → 그달 마지막 날
    private val MONTH_YEAR = Regex("""(?<!\d)(\d{1,2})\s*[-/.]\s*(20\d{2}|\d{2})(?![\d/.-])""")
    // 24 OCT 2026, OCT 24 2026, 24-OUT-26, NOV 2026
    private val NAMED = Regex("""(?<!\d)(\d{1,2})?[\s\-/.]*(?:de\s+)?((?:${ReceiptParser.MONTHS})[a-zà-ú]*)\.?[\s\-/.,]*(?:de\s+)?(\d{1,2}[\s,]+)?(20\d{2}|\d{2})(?!\d)""", RegexOption.IGNORE_CASE)

    fun parse(text: String, now: Long = System.currentTimeMillis(), locale: Locale = Locale.getDefault()): Long? {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val candidates = mutableListOf<Pair<Long, Int>>() // 날짜, 점수

        lines.forEachIndexed { i, line ->
            val upper = line.uppercase()
            val hasKeyword = KEYWORDS.any { upper.contains(it) }
            val prevHasKeyword = i > 0 && KEYWORDS.any { lines[i - 1].uppercase().contains(it) }
            val isMakeLine = MAKE_KEYWORDS.any { upper.contains(it) } && !hasKeyword

            val dates = mutableListOf<Long>()
            FULL.findAll(line).forEach { m -> toDate(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt(), now)?.let(dates::add) }
            if (dates.isEmpty()) {
                if (locale.language == "ko") {
                    SHORT.findAll(line).forEach { m -> toDate(2000 + m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt(), now)?.let(dates::add) }
                } else {
                    // 미국은 월/일/년, 인도·멕시코·브라질은 일/월/년. 한쪽이 12보다 크면 그쪽이 일
                    val monthFirst = locale.country == "US" || (locale.language == "en" && locale.country.isEmpty())
                    DMY.findAll(line).forEach { m ->
                        val a = m.groupValues[1].toInt(); val b = m.groupValues[2].toInt()
                        val y = m.groupValues[3].let { if (it.length == 2) 2000 + it.toInt() else it.toInt() }
                        val (month, day) = when { a > 12 -> b to a; b > 12 -> a to b; monthFirst -> a to b; else -> b to a }
                        toDate(y, month, day, now)?.let(dates::add)
                    }
                }
            }
            if (dates.isEmpty()) {
                NAMED.findAll(line).forEach { m ->
                    val month = ReceiptParser.monthFromName(m.groupValues[2]) ?: return@forEach
                    val y = m.groupValues[4].let { if (it.length == 2) 2000 + it.toInt() else it.toInt() }
                    val day = (m.groupValues[1].ifEmpty { m.groupValues[3].trim(' ', ',') }).toIntOrNull()
                    (if (day != null) toDate(y, month, day, now) else endOfMonth(y, month, now))?.let(dates::add)
                }
            }
            if (dates.isEmpty() && (hasKeyword || prevHasKeyword)) {
                MONTH_YEAR.findAll(line).forEach { m ->
                    val y = m.groupValues[2].let { if (it.length == 2) 2000 + it.toInt() else it.toInt() }
                    endOfMonth(y, m.groupValues[1].toInt(), now)?.let(dates::add)
                }
            }
            if (dates.isEmpty() && (hasKeyword || prevHasKeyword)) {
                COMPACT.findAll(line).forEach { m -> toDate(2000 + m.groupValues[2].toInt(), m.groupValues[3].toInt(), m.groupValues[4].toInt(), now)?.let(dates::add) }
            }

            for (d in dates) {
                val score = when {
                    hasKeyword -> 3
                    prevHasKeyword -> 2
                    isMakeLine -> -5
                    else -> 0
                }
                candidates.add(d to score)
            }
        }
        if (candidates.isEmpty()) return null
        // 점수가 같으면 더 늦은 날짜(제조일보다 소비기한이 뒤)
        return candidates.maxWith(compareBy<Pair<Long, Int>> { it.second }.thenBy { it.first }).first
    }

    private fun endOfMonth(year: Int, month: Int, now: Long): Long? {
        if (month !in 1..12) return null
        val last = Calendar.getInstance().apply { clear(); set(year, month - 1, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH)
        return toDate(year, month, last, now)
    }

    // 한 달 전 ~ 5년 뒤만 소비기한으로 인정
    private fun toDate(year: Int, month: Int, day: Int, now: Long): Long? {
        if (month !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance().apply {
            isLenient = false
            clear()
            set(year, month - 1, day, 23, 59, 59)
        }
        val millis = try { cal.timeInMillis } catch (_: Exception) { return null }
        val dayMs = 24L * 60 * 60 * 1000
        if (millis < now - 30 * dayMs || millis > now + 5 * 365 * dayMs) return null
        return millis
    }
}
