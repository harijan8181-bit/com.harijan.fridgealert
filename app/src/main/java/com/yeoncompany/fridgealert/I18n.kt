package com.yeoncompany.fridgealert

import android.content.Context
import org.json.JSONObject
import java.util.Locale

// 화면 문구 번역.
// 코드에는 한국어 원문을 그대로 쓰고 t("원문")으로 감싸면, 기기 언어에 맞는 번역을 assets/i18n/<언어>.json 에서 찾는다.
// 지원: 한국어(원문) · 영어(기본) · 스페인어 · 포르투갈어 · 힌디어. 그 밖의 언어는 영어로 보인다.
// 번역이 빠지면 영어 → 원문 순으로 대신 보여 주고, 단위 테스트(I18nTest)가 빠진 번역을 잡아낸다.
object I18n {
    val SUPPORTED = listOf("ko", "en", "es", "pt", "hi")

    @Volatile private var appContext: Context? = null
    private val tables = HashMap<String, Map<String, String>>()

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    // 지금 기기 언어에 해당하는 앱 언어
    fun language(locale: Locale = Locale.getDefault()): String =
        locale.language.let { if (it in SUPPORTED) it else "en" }

    private fun table(lang: String): Map<String, String> = synchronized(tables) {
        tables.getOrPut(lang) {
            val ctx = appContext ?: return@getOrPut emptyMap()
            try {
                val json = ctx.assets.open("i18n/$lang.json").bufferedReader().use { it.readText() }
                val obj = JSONObject(json)
                obj.keys().asSequence().associateWith { obj.getString(it) }
            } catch (_: Exception) {
                emptyMap()
            }
        }
    }

    fun translate(source: String, lang: String = language()): String {
        if (lang == "ko") return source
        return table(lang)[source] ?: table("en")[source] ?: source
    }
}

// 한국어 원문 → 기기 언어 문구. 자리 표시자(%1$s, %2$d …)가 있으면 args로 채운다.
fun t(source: String, vararg args: Any?): String {
    val text = I18n.translate(source)
    return if (args.isEmpty()) text else String.format(Locale.getDefault(), text, *args)
}
