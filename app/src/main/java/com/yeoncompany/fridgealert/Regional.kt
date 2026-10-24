package com.yeoncompany.fridgealert

import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URLEncoder
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Currency
import java.util.Date
import java.util.Locale

// 나라·언어마다 다른 표시(보관 위치·분류 이름, 날짜, 돈, 레시피 검색)를 한곳에 모았다.
// DB에는 보관 위치·분류가 한국어 코드("냉장", "유제품" …)로 저장되므로, 화면에 보일 때만 이 함수들로 바꾼다.

val STORAGE_CODES = listOf("냉장", "냉동", "실온")

fun storageLabel(code: String): String = when (code) {
    "냉장" -> t("냉장")
    "냉동" -> t("냉동")
    "실온" -> t("실온")
    "전체" -> t("전체")
    else -> code
}

fun categoryName(code: String): String = when (code) {
    "유제품" -> t("유제품")
    "신선식품" -> t("신선식품")
    "육류" -> t("육류")
    "수산물" -> t("수산물")
    "채소" -> t("채소")
    "과일" -> t("과일")
    "냉동식품" -> t("냉동식품")
    "가공식품" -> t("가공식품")
    "베이커리" -> t("베이커리")
    "반찬" -> t("반찬")
    "일반" -> t("일반")
    else -> code
}

fun sortLabel(mode: String): String = when (mode) {
    "기한순" -> t("기한순")
    "등록순" -> t("등록순")
    "이름순" -> t("이름순")
    else -> mode
}

// ---- 날짜 ----
private fun datePattern(locale: Locale, withYear: Boolean): String = when {
    locale.language == "ko" -> if (withYear) "yyyy.MM.dd" else "MM.dd"
    locale.country == "US" || (locale.language == "en" && locale.country.isEmpty()) -> if (withYear) "MM/dd/yyyy" else "MM/dd"
    else -> if (withYear) "dd/MM/yyyy" else "dd/MM"   // 인도·멕시코·브라질 등 일/월/년
}

fun formatDate(timestamp: Long, locale: Locale = Locale.getDefault()): String =
    SimpleDateFormat(datePattern(locale, true), locale).format(Date(timestamp))

fun formatShortDate(timestamp: Long, locale: Locale = Locale.getDefault()): String =
    SimpleDateFormat(datePattern(locale, false), locale).format(Date(timestamp))

// ---- 돈 ----
// 가격은 그 나라 통화의 가장 작은 단위(원·센트·파이사·센타보)로 정수 저장한다. 예: $3.99 → 399
fun currentCurrency(locale: Locale = Locale.getDefault()): Currency =
    try {
        if (locale.country.isNotEmpty()) Currency.getInstance(locale) else Currency.getInstance(fallbackCountry(locale.language))
    } catch (_: Exception) {
        Currency.getInstance("USD")
    }

private fun fallbackCountry(lang: String): Locale = when (lang) {
    "ko" -> Locale.KOREA
    "hi" -> Locale("hi", "IN")
    "pt" -> Locale("pt", "BR")
    "es" -> Locale("es", "MX")
    else -> Locale.US
}

private fun fractionDigits(currency: Currency) = currency.defaultFractionDigits.coerceAtLeast(0)

fun formatMoney(minor: Int, locale: Locale = Locale.getDefault()): String {
    val currency = currentCurrency(locale)
    val digits = fractionDigits(currency)
    val format = NumberFormat.getCurrencyInstance(if (locale.country.isEmpty()) fallbackCountry(locale.language) else locale).apply {
        this.currency = currency
        // 한국 원화는 "₩4,500" 대신 익숙한 "4,500원"
        maximumFractionDigits = digits
        minimumFractionDigits = digits
    }
    if (currency.currencyCode == "KRW") return String.format(Locale.KOREA, "%,d원", minor)
    return format.format(BigDecimal(minor).movePointLeft(digits))
}

// 입력 칸의 글자("3.99", "3,99", "4500") → 가장 작은 단위 정수
fun parseMoneyInput(text: String, locale: Locale = Locale.getDefault()): Int? {
    val cleaned = text.trim().replace(" ", "")
    if (cleaned.isEmpty()) return null
    val digits = fractionDigits(currentCurrency(locale))
    // 마지막 구분자가 소수점(뒤에 1~2자리)이면 소수로, 아니면 천 단위 구분으로 본다
    val lastSep = cleaned.indexOfLast { it == '.' || it == ',' }
    val normalized = if (lastSep >= 0 && cleaned.length - lastSep - 1 in 1..2 && digits > 0) {
        cleaned.substring(0, lastSep).replace(".", "").replace(",", "") + "." + cleaned.substring(lastSep + 1)
    } else {
        cleaned.replace(".", "").replace(",", "")
    }
    return try {
        BigDecimal(normalized).movePointRight(digits).setScale(0, RoundingMode.HALF_UP).toInt().takeIf { it > 0 }
    } catch (_: Exception) {
        null
    }
}

// 저장된 정수 → 입력 칸에 다시 보여 줄 글자
fun moneyInputText(minor: Int?, locale: Locale = Locale.getDefault()): String {
    if (minor == null) return ""
    val digits = fractionDigits(currentCurrency(locale))
    return BigDecimal(minor).movePointLeft(digits).toPlainString()
}

fun currencySymbol(locale: Locale = Locale.getDefault()): String =
    currentCurrency(locale).let { if (it.currencyCode == "KRW") "원" else it.getSymbol(if (locale.country.isEmpty()) fallbackCountry(locale.language) else locale) }

// 가격을 모르는 품목 1개당 추정 금액 (리포트용)
fun estimatedPricePerItem(locale: Locale = Locale.getDefault()): Int = when (currentCurrency(locale).currencyCode) {
    "KRW" -> 4500
    "INR" -> 10000   // ₹100
    "MXN" -> 5000    // $50
    "BRL" -> 1500    // R$15
    "USD" -> 400     // $4
    else -> 400
}

// ---- 레시피 검색 ----
fun recipeSearchUrl(ingredients: List<String>, locale: Locale = Locale.getDefault()): String {
    val words = ingredients.joinToString(" ")
    return when (I18n.language(locale)) {
        "ko" -> "https://m.10000recipe.com/recipe/list.html?q=" + URLEncoder.encode(words, "UTF-8")
        "es" -> "https://www.google.com/search?q=" + URLEncoder.encode("receta con $words", "UTF-8")
        "pt" -> "https://www.google.com/search?q=" + URLEncoder.encode("receita com $words", "UTF-8")
        "hi" -> "https://www.google.com/search?q=" + URLEncoder.encode("$words recipe", "UTF-8")
        else -> "https://www.google.com/search?q=" + URLEncoder.encode("recipe with $words", "UTF-8")
    }
}
