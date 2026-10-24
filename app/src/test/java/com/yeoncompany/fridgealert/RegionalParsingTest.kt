package com.yeoncompany.fridgealert

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

// 미국·멕시코·브라질·인도 영수증과 포장지 날짜 인식
class RegionalParsingTest {
    private val US = Locale.US
    private val MX = Locale("es", "MX")
    private val BR = Locale("pt", "BR")
    private val IN = Locale("en", "IN")

    private fun ymd(millis: Long?): String? = millis?.let {
        val c = Calendar.getInstance().apply { timeInMillis = it }
        "%04d-%02d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    // 오늘 기준 며칠 전을 원하는 형식으로
    private fun daysAgo(days: Int, monthFirst: Boolean): String {
        val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -days) }
        val m = "%02d".format(c.get(Calendar.MONTH) + 1)
        val d = "%02d".format(c.get(Calendar.DAY_OF_MONTH))
        return if (monthFirst) "$m/$d/${c.get(Calendar.YEAR)}" else "$d/$m/${c.get(Calendar.YEAR)}"
    }

    private fun expected(days: Int) = ymd(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -days) }.timeInMillis)

    @Test
    fun `미국 영수증 - 월일년, 달러, 세금 표시`() {
        val r = ReceiptParser.parse(
            """
            WALMART SUPERCENTER
            ${daysAgo(2, monthFirst = true)} 14:22
            GV WHOLE MILK 1 GAL   3.48 N
            BANANAS               1.18 N
            2.04 lb @ 0.58 /lb
            CHICKEN BREAST        8.97 F
            SUBTOTAL             13.63
            TAX 1                 0.00
            TOTAL                13.63
            VISA TEND            13.63
            """.trimIndent(), US
        )
        assertEquals(expected(2), ymd(r.purchaseDateMillis))
        assertEquals(listOf("GV WHOLE MILK", "BANANAS", "CHICKEN BREAST"), r.items.map { it.name })
        assertEquals(listOf(348, 118, 897), r.items.map { it.price })
        assertEquals("유제품", r.items[0].category)
        assertEquals("육류", r.items[2].category)
    }

    @Test
    fun `멕시코 영수증 - 일월년, 페소, IVA`() {
        val r = ReceiptParser.parse(
            """
            SORIANA
            ${daysAgo(1, monthFirst = false)}
            LECHE LALA 1L         28.50
            TORTILLA DE MAIZ 1KG  22.00
            AGUACATE HASS         45.90
            SUBTOTAL              96.40
            IVA                    0.00
            TOTAL                 96.40
            EFECTIVO             100.00
            CAMBIO                 3.60
            """.trimIndent(), MX
        )
        assertEquals(expected(1), ymd(r.purchaseDateMillis))
        assertEquals(listOf("LECHE LALA", "TORTILLA DE MAIZ", "AGUACATE HASS"), r.items.map { it.name })
        assertEquals(listOf(2850, 2200, 4590), r.items.map { it.price })
        assertEquals("실온", r.items[2].storageType)
    }

    @Test
    fun `브라질 영수증 - 쉼표 소수, 악센트 보존`() {
        val r = ReceiptParser.parse(
            """
            CARREFOUR
            CNPJ 45.543.915/0001-81
            ${daysAgo(3, monthFirst = false)} 18:40
            LEITE INTEGRAL 1L     R$ 4,99
            PÃO FRANCÊS KG        R$ 12,50
            FRANGO PEITO          R$ 1.234,56
            TOTAL                 R$ 1.252,05
            TROCO                 R$ 0,00
            """.trimIndent(), BR
        )
        assertEquals(expected(3), ymd(r.purchaseDateMillis))
        assertEquals(listOf("LEITE INTEGRAL", "PÃO FRANCÊS", "FRANGO PEITO"), r.items.map { it.name })
        assertEquals(listOf(499, 1250, 123456), r.items.map { it.price })
        assertEquals("베이커리", r.items[1].category)
    }

    @Test
    fun `인도 영수증 - 루피, GST 줄 제외, 월 이름 날짜`() {
        val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val mon = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")[c.get(Calendar.MONTH)]
        val r = ReceiptParser.parse(
            """
            DMART
            GSTIN 27AABCA1234A1Z5
            Date: ${c.get(Calendar.DAY_OF_MONTH)}-$mon-${c.get(Calendar.YEAR)}
            AMUL TAAZA MILK 500ML   ₹27.00
            PANEER 200G             ₹90.00
            TOMATO 1KG              ₹40.00
            CGST 2.5%               ₹3.93
            NET AMT                 ₹160.93
            """.trimIndent(), IN
        )
        assertEquals(expected(1), ymd(r.purchaseDateMillis))
        assertEquals(listOf("AMUL TAAZA MILK", "PANEER", "TOMATO"), r.items.map { it.name })
        assertEquals(listOf(2700, 9000, 4000), r.items.map { it.price })
        assertEquals("채소", r.items[2].category)
    }

    @Test
    fun `사전 - 단어 단위로 맞춘다`() {
        assertEquals("일반", ShelfLifeMapper.getDefaultPreset("FRESH SPEAR").category) // res·pear 오인 없음
        assertEquals("과일", ShelfLifeMapper.getDefaultPreset("Pears").category)
        assertEquals("유제품", ShelfLifeMapper.getDefaultPreset("Almond milk").category)
        assertTrue(ShelfLifeMapper.openedDays("leche entera") <= 3)
        assertEquals("반찬", ShelfLifeMapper.getDefaultPreset("포기김치").category)
    }

    @Test
    fun `포장지 날짜 - 나라별 표기`() {
        val now = Calendar.getInstance().apply { clear(); set(2026, Calendar.OCTOBER, 22, 12, 0) }.timeInMillis
        assertEquals("2026-11-03", ymd(ExpiryDateParser.parse("USE BY 11/03/2026", now, US)))
        assertEquals("2026-11-03", ymd(ExpiryDateParser.parse("CAD 03/11/26", now, MX)))
        assertEquals("2026-11-03", ymd(ExpiryDateParser.parse("FAB 10/10/26\nVAL 03/11/26", now, BR)))
        assertEquals("2026-12-31", ymd(ExpiryDateParser.parse("BEST BEFORE 12/2026", now, IN)))
        assertEquals("2026-11-24", ymd(ExpiryDateParser.parse("EXP 24 NOV 2026", now, IN)))
        assertEquals("2026-12-05", ymd(ExpiryDateParser.parse("CONSUMIR ANTES DEL 05 DIC 2026", now, MX)))
    }

    @Test
    fun `돈 형식`() {
        assertEquals(399, parseMoneyInput("3.99", US))
        assertEquals(499, parseMoneyInput("4,99", BR))
        assertEquals(123456, parseMoneyInput("1.234,56", BR))
        assertEquals(4500, parseMoneyInput("4500", Locale.KOREA))
        assertEquals("4,500원", formatMoney(4500, Locale.KOREA))
        assertEquals("$3.99", formatMoney(399, US))
        assertEquals("3.99", moneyInputText(399, US))
    }
}
