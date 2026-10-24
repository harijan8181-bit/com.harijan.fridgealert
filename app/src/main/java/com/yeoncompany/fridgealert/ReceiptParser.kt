package com.yeoncompany.fridgealert

import java.util.Calendar
import java.util.Locale

// ==========================================
// 3. 영수증 OCR 정제 & 매핑
// ==========================================
data class ParsedItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    var name: String,
    var category: String,
    var storageType: String = "냉장",
    var quantity: Int = 1,
    var shelfDays: Int,
    var isChecked: Boolean = true,
    var price: Int? = null
)

data class ReceiptParseResult(
    val purchaseDateMillis: Long,
    val items: List<ParsedItem>
)

object ShelfLifeMapper {
    data class PresetResult(val category: String, val storageType: String, val days: Int)

    // 사전(FoodDictionary)에 없는 품목은 "일반 · 냉장 · 7일"
    fun getDefaultPreset(name: String): PresetResult =
        FoodDictionary.find(name)?.let { PresetResult(it.category, it.storage, it.days) }
            ?: PresetResult("일반", "냉장", 7)

    // 개봉 후 권장 보관 일수 (모르는 품목은 3일)
    fun openedDays(name: String): Int = FoodDictionary.find(name)?.openedDays ?: 3
}

// 영수증 OCR 글자 → 품목 목록. 나라마다 다른 날짜 순서·금액 형식·합계 줄 표기를 locale로 구분한다.
object ReceiptParser {
    // 한국어는 글자 포함으로, 그 밖의 언어는 단어 단위로 거른다 (CARD가 CARDAMOM에 걸리지 않게)
    private val NOISE_KO = listOf(
        "상호", "대표", "사업자", "전화", "주소", "영수증", "카드", "승인",
        "부가세", "과세", "면세", "합계", "할인", "결제", "거스름돈", "포인트", "현금", "가맹점",
        "단가", "수량", "금액", "쿠폰", "매출", "문의", "반품", "교환", "매장", "점포", "사업장"
    )
    private val NOISE_WORDS = Regex(
        """\b(""" + listOf(
            // 공통·영어(미국·인도)
            "TEL", "PHONE", "POS", "TOTAL", "SUBTOTAL", "SUB TOTAL", "TAX", "TAXES", "VAT", "GST", "CGST", "SGST", "IGST", "GSTIN", "HSN", "FSSAI", "CIN", "MRP",
            "CASH", "CARD", "VISA", "MASTERCARD", "AMEX", "DEBIT", "CREDIT", "CHANGE", "BALANCE", "AMOUNT", "ITEMS", "QTY", "RECEIPT", "INVOICE", "BILL",
            "THANK", "THANKS", "CASHIER", "TERMINAL", "AUTH", "APPROVAL", "APPROVED", "TRANS", "TRANSACTION", "SAVINGS", "SAVED", "DISCOUNT", "COUPON",
            "MEMBER", "POINTS", "REWARDS", "STORE", "MANAGER", "WWW", "UPI", "PAYTM", "ROUND OFF", "NET AMT",
            // 스페인어(멕시코)
            "SUBTOTAL", "IVA", "IEPS", "EFECTIVO", "TARJETA", "CAMBIO", "PAGO", "ARTICULOS", "ARTÍCULOS", "TICKET", "FOLIO", "RFC", "CAJA", "CAJERO",
            "GRACIAS", "DESCUENTO", "AHORRO", "PUNTOS", "FACTURA", "IMPORTE",
            // 포르투갈어(브라질)
            "VALOR", "DINHEIRO", "CARTAO", "CARTÃO", "TROCO", "CNPJ", "CPF", "CUPOM", "FISCAL", "NFC-E", "NFCE", "SAT", "ITENS", "QTD", "TRIBUTOS",
            "DESCONTO", "OBRIGADO", "OPERADOR", "PIX", "CONSUMIDOR"
        ).joinToString("|") { Regex.escape(it) } + """)\b""",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawText: String, locale: Locale = Locale.getDefault()): ReceiptParseResult {
        val results = mutableListOf<ParsedItem>()
        val lines = rawText.lines()
        val decimals = currentCurrency(locale).defaultFractionDigits > 0

        val purchaseDateMillis = lines.firstNotNullOfOrNull { findDate(it, locale) } ?: System.currentTimeMillis()

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.length < 2) continue
            if (NOISE_KO.any { trimmed.contains(it) } || NOISE_WORDS.containsMatchIn(trimmed)) continue
            if (isStoreNameLine(trimmed)) continue
            if (findDate(trimmed, locale) != null && findPrice(trimmed, decimals) == null) continue

            val detectedQty = QTY_PATTERNS.firstNotNullOfOrNull { it.find(trimmed)?.groupValues?.get(1)?.toIntOrNull() }
                ?.takeIf { it in 1..99 } ?: 1

            var cleaned = trimmed
                // "1L", "300g", "30구", "16 oz" 같은 용량 표기가 "L", "g", "구"로 남지 않도록 단위째 제거
                .replace(UNITS, "")
                .replace(Regex("""[$₹]|R\$|MX\$"""), " ")
                .replace(Regex("""[\d.,]+(\s*원|\s*개|\s*EA|\s*입)?"""), "")
                // 글자(모든 언어)·숫자·공백만 남긴다 (예전엔 \w라 악센트·힌디 글자가 지워졌음)
                .replace(Regex("""[^\p{L}\p{M}\p{N}\s]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
                // 미국 영수증 끝의 세금 표시 글자(F, N, T, X …)
                .replace(Regex("""(\s+[A-Z]){1,2}$"""), "")
                // 숫자가 빠지고 남은 단위 글자(KG, lb …)
                .replace(LONE_UNITS, "")
                .replace(Regex("""\s+"""), " ")
                .trim()

            if (cleaned.length < 2) continue
            if (cleaned.all { it.isDigit() || it.isWhitespace() }) continue

            val preset = ShelfLifeMapper.getDefaultPreset(cleaned)
            results.add(
                ParsedItem(
                    name = cleaned,
                    category = preset.category,
                    storageType = preset.storageType,
                    quantity = detectedQty,
                    shelfDays = preset.days,
                    isChecked = true,
                    price = findPrice(trimmed, decimals)
                )
            )
        }
        return ReceiptParseResult(purchaseDateMillis, results.distinctBy { it.name.lowercase() })
    }

    private val UNITS = Regex(
        """\d+([.,]\d+)?\s*(kg|g|gr|grs|ml|mL|L|l|lt|ltr|oz|fl ?oz|lb|lbs|ct|pk|pack|un|und|pza|pzas|pç|pc|pcs|dz|gal|구|봉|팩|매|통|망|단)(?![가-힣A-Za-z])""",
        RegexOption.IGNORE_CASE
    )
    private val LONE_UNITS = Regex("""(?<![\p{L}])(kg|g|gr|ml|l|lt|ltr|oz|lb|lbs|ct|pk|un|und|pza|pzas|pc|pcs|ea|kgs)(?![\p{L}])""", RegexOption.IGNORE_CASE)
    const val MONTHS = "jan|ene|feb|fev|mar|apr|abr|may|mai|jun|jul|aug|ago|sep|set|oct|out|nov|dec|dic|dez"
    private val QTY_PATTERNS = listOf(
        Regex("""(\d+)\s*(개|EA|입)"""),
        Regex("""(?<![\d.,])(\d{1,2})\s*[@xX×]\s*\$?\d"""),         // 2 @ 1.99, 3 x 10.00
        Regex("""(?:QTY|CANT|QTD)\.?\s*:?\s*(\d{1,2})""", RegexOption.IGNORE_CASE)
    )

    // ---- 금액 ----
    // 원화: 줄에서 마지막 금액(보통 합계 칸). 용량(300g)·수량(2개)·바코드 숫자는 제외
    private val MONEY_KRW = Regex("""(?<![\d.,])(\d{1,3}(?:,\d{3})+|\d{3,7})(?![\d,]|\s*(kg|g|ml|mL|L|l|구|봉|팩|매|통|망|단|개|EA|입))""")
    // 달러·헤알·페소·루피: 소수 둘째 자리까지 (3.99, 1.234,56). 단가(/lb)·무게(0.59 lb)는 제외
    private val MONEY_DECIMAL = Regex("""(?<![\d.,])(\d{1,4}(?:[.,]\d{3})*[.,]\d{2})(?![\d])(?!\s*(/|lb|kg|oz|g\b))""", RegexOption.IGNORE_CASE)

    // 반환값은 그 통화의 가장 작은 단위 (원화는 원, 달러는 센트)
    fun findPrice(line: String, decimals: Boolean = false): Int? {
        if (!decimals) {
            return MONEY_KRW.findAll(line).mapNotNull { it.groupValues[1].replace(",", "").toIntOrNull() }
                .filter { it in 100..1_000_000 }
                .lastOrNull()
        }
        return MONEY_DECIMAL.findAll(line).mapNotNull { m ->
            val v = m.groupValues[1]
            val sep = v.indexOfLast { it == '.' || it == ',' }
            (v.substring(0, sep).replace(".", "").replace(",", "") + v.substring(sep + 1)).toIntOrNull()
        }.filter { it in 1..10_000_000 }.lastOrNull()
    }

    // ---- 날짜 ----
    // 2026-10-22, 2026.10.22, 2026년 10월 22일 (모든 나라)
    private val FULL_DATE = Regex("""(20\d{2})\s*[-/.년]\s*(\d{1,2})\s*[-/.월]\s*(\d{1,2})""")
    // 26.10.22 (한국만 — 다른 나라는 같은 모양이 일.월.년)
    private val SHORT_DATE_KO = Regex("""(?<!\d)(\d{2})[-/.](\d{1,2})[-/.](\d{1,2})(?!\d)""")
    // 10/24/2026(미국 월/일), 24/10/2026(인도·멕시코·브라질 일/월), 연도 2자리도
    private val NUMERIC_DATE = Regex("""(?<!\d)(\d{1,2})[-/.](\d{1,2})[-/.](20\d{2}|\d{2})(?!\d)""")
    // 24-Oct-2026, Oct 24 2026, 24 OCT 26, 24 de octubre de 2026
    private val NAMED_DATE = Regex("""(?<!\d)(\d{1,2})[\s\-/.]*(?:de\s+)?((?:$MONTHS)[a-zà-ú]*)\.?[\s\-/.,]*(?:de\s+)?(20\d{2}|\d{2})(?!\d)""", RegexOption.IGNORE_CASE)
    private val NAMED_DATE_US = Regex("""(?<![A-Za-z])((?:$MONTHS)[a-z]*)\.?\s+(\d{1,2}),?\s+(20\d{2})""", RegexOption.IGNORE_CASE)

    fun monthFromName(name: String): Int? {
        val n = name.lowercase().take(3)
        return when (n) {
            "jan", "ene" -> 1
            "feb", "fev" -> 2
            "mar" -> 3
            "apr", "abr" -> 4
            "may", "mai" -> 5
            "jun" -> 6
            "jul" -> 7
            "aug", "ago" -> 8
            "sep", "set" -> 9
            "oct", "out" -> 10
            "nov" -> 11
            "dec", "dic", "dez" -> 12
            else -> null
        }
    }

    fun findDate(line: String, locale: Locale = Locale.getDefault()): Long? {
        FULL_DATE.find(line)?.let { m ->
            toValidDate(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())?.let { return it }
        }
        if (locale.language == "ko") {
            SHORT_DATE_KO.find(line)?.let { m ->
                toValidDate(2000 + m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())?.let { return it }
            }
        }
        NAMED_DATE.findAll(line).forEach { m ->
            val month = monthFromName(m.groupValues[2]) ?: return@forEach
            toValidDate(fullYear(m.groupValues[3]), month, m.groupValues[1].toInt())?.let { return it }
        }
        NAMED_DATE_US.find(line)?.let { m ->
            val month = monthFromName(m.groupValues[1])
            if (month != null) toValidDate(m.groupValues[3].toInt(), month, m.groupValues[2].toInt())?.let { return it }
        }
        NUMERIC_DATE.find(line)?.let { m ->
            val a = m.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            val year = fullYear(m.groupValues[3])
            val monthFirst = locale.country == "US" || (locale.language == "en" && locale.country.isEmpty())
            // 한쪽이 12보다 크면 그쪽이 일
            val (month, day) = when {
                a > 12 -> b to a
                b > 12 -> a to b
                monthFirst -> a to b
                else -> b to a
            }
            toValidDate(year, month, day)?.let { return it }
        }
        return null
    }

    private fun fullYear(y: String) = if (y.length == 2) 2000 + y.toInt() else y.toInt()

    // 존재하지 않는 날짜, 미래 날짜, 2년보다 오래된 날짜는 전화번호·바코드 등 오인식으로 보고 버린다
    private fun toValidDate(year: Int, month: Int, day: Int): Long? {
        if (month !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance().apply {
            isLenient = false
            clear()
            set(year, month - 1, day)
        }
        val millis = try { cal.timeInMillis } catch (_: Exception) { return null }
        val now = System.currentTimeMillis()
        val twoYears = 2L * 365 * 24 * 60 * 60 * 1000
        if (millis > now + 24L * 60 * 60 * 1000 || millis < now - twoYears) return null
        return millis
    }

    private val STORE_WORDS_KO = listOf(
        "이마트", "홈플러스", "롯데마트", "코스트코", "트레이더스", "하나로", "노브랜드",
        "세븐일레븐", "이마트24", "편의점", "슈퍼", "마트", "상회", "식자재"
    )
    private val STORE_WORDS = Regex(
        """\b(""" + listOf(
            "GS25", "CU", "WALMART", "WAL-MART", "TARGET", "COSTCO", "KROGER", "SAFEWAY", "PUBLIX", "ALDI", "WHOLE FOODS", "TRADER JOE", "H-E-B", "HEB",
            "MEIJER", "WALGREENS", "CVS", "SUPERCENTER", "SUPERMARKET", "MARKET", "GROCERY",
            "OXXO", "SORIANA", "CHEDRAUI", "BODEGA AURRERA", "AURRERA", "LA COMER", "SUPERAMA", "CITY MARKET", "SMART", "SUPERMERCADO", "TIENDA",
            "CARREFOUR", "ASSAI", "ATACADAO", "ATACADÃO", "PAO DE ACUCAR", "PÃO DE AÇÚCAR", "EXTRA", "DIA", "MERCADO", "ATACADO",
            "DMART", "D MART", "BIG BAZAAR", "RELIANCE", "SMART BAZAAR", "SPENCER", "STAR BAZAAR", "NATURE'S BASKET", "MORE", "BLINKIT", "ZEPTO", "SWIGGY"
        ).joinToString("|") { Regex.escape(it) } + """)\b""",
        RegexOption.IGNORE_CASE
    )
    private val PRICE_LIKE = Regex("""\d{1,3}(,\d{3})+|\d{4,}|\d+[.,]\d{2}""")

    // 가격이 없는 줄 중 [상호] 형태, "~점"으로 끝나는 지점명, 마트·편의점 이름이 든 줄은 상호명으로 본다
    // (가격이 있으면 "이마트 피코크 ..." 같은 상품일 수 있으니 남긴다)
    private fun isStoreNameLine(line: String): Boolean {
        if (PRICE_LIKE.containsMatchIn(line)) return false
        if (line.startsWith("[") && line.endsWith("]")) return true
        if (Regex("""\S+점$""").containsMatchIn(line)) return true
        return STORE_WORDS_KO.any { line.contains(it) } || STORE_WORDS.containsMatchIn(line)
    }
}
