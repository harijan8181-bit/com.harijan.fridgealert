package com.yeoncompany.fridgealert

import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// 화면 문구 번역 검사: 모든 원문이 4개 언어에 다 있고, 번역이 원문에 없는 자리 표시자(%1$s …)를 쓰지 않는지
class I18nTest {
    private fun load(lang: String): Map<String, String> {
        val obj = JSONObject(File("src/main/assets/i18n/$lang.json").readText())
        return obj.keys().asSequence().associateWith { obj.getString(it) }
    }

    private val placeholder = Regex("""%\d+\$[sd]""")

    @Test
    fun `모든 언어에 번역이 다 있다`() {
        val ko = load("ko").keys
        for (lang in listOf("en", "es", "pt", "hi")) {
            val missing = ko - load(lang).keys
            assertTrue("$lang 번역 없음: $missing", missing.isEmpty())
        }
    }

    @Test
    fun `번역에 원문에 없는 자리 표시자가 없다`() {
        val ko = load("ko").keys
        for (lang in listOf("en", "es", "pt", "hi")) {
            val table = load(lang)
            for (key in ko) {
                val want = placeholder.findAll(key).map { it.value }.toSortedSet()
                val got = placeholder.findAll(table.getValue(key)).map { it.value }.toSortedSet()
                // 같은 값을 두 번 쓰는 원문(D-3 (3일 남음))은 번역에서 하나만 써도 된다
                assertTrue("$lang: $key → $got", want.containsAll(got) && (want.isEmpty() == got.isEmpty()))
            }
        }
    }
}
