package com.yeoncompany.fridgealert

// 품목 이름 → 분류·보관 위치·기본 보관 일수 사전 (한국어·영어·스페인어·포르투갈어·힌디어, 인도는 로마자 표기도)
// 위에서부터 처음 맞는 규칙을 쓰므로 더 구체적인 것을 위에 둔다 (예: 김치 → 김, 아몬드 우유 → 우유).
// 분류·보관 위치 값은 DB에 저장되는 한국어 코드이고, 화면에는 categoryName()/storageLabel()로 번역해 보인다.
object FoodDictionary {
    class Rule(
        val category: String,
        val storage: String,
        val days: Int,
        val openedDays: Int?,
        val keywords: List<String>
    )

    private fun r(category: String, storage: String, days: Int, openedDays: Int?, vararg keywords: String) =
        Rule(category, storage, days, openedDays, keywords.toList())

    val RULES = listOf(
        // ---- 유제품 ----
        r("유제품", "냉장", 10, 2, "요거트", "요구르트", "yogurt", "yoghurt", "yogur", "iogurte", "danone", "dahi", "दही", "curd"),
        r("유제품", "냉장", 7, 3, "paneer", "पनीर", "queso fresco", "requeijão", "requeijao", "cottage", "ricotta"),
        r("유제품", "냉장", 30, 7, "치즈", "cheese", "queso", "queijo", "mozzarella", "cheddar", "parmesan"),
        r("유제품", "냉장", 30, 30, "버터", "butter", "mantequilla", "manteiga", "मक्खन", "ghee", "घी"),
        r("유제품", "냉장", 7, 3, "주스", "juice", "jugo", "suco"),
        r("유제품", "냉장", 14, 3, "우유", "밀크", "milk", "leche", "leite", "दूध", "doodh", "lassi", "crema", "creme de leite", "cream"),
        // ---- 김치·배추 (김·배보다 먼저) ----
        r("반찬", "냉장", 30, 14, "김치", "kimchi"),
        r("채소", "냉장", 7, null, "배추", "양배추", "cabbage", "repollo", "col ", "repolho", "पत्ता गोभी", "patta gobhi"),
        // ---- 달걀·두부 ----
        r("신선식품", "냉장", 30, null, "계란", "달걀", "란", "egg", "huevo", "ovo", "ovos", "अंडा", "anda"),
        r("신선식품", "냉장", 5, 2, "두부", "콩나물", "숙주", "tofu", "sprouts", "germinado", "broto"),
        // ---- 가공육 ----
        r("육류", "냉장", 7, 3, "햄", "소시지", "베이컨", "ham", "bacon", "sausage", "salami", "hot dog", "jamón", "jamon", "tocino", "salchicha", "chorizo", "presunto", "salsicha", "linguiça", "linguica", "mortadela"),
        // ---- 고기 ----
        r("육류", "냉장", 3, null, "삼겹", "목살", "소고기", "한우", "돼지", "닭", "chicken", "beef", "pork", "steak", "ground", "mince", "turkey", "lamb", "mutton",
            "pollo", "res", "carne", "cerdo", "bistec", "molida", "frango", "porco", "picanha", "patinho", "चिकन", "मटन", "murgh"),
        // ---- 냉동 ----
        r("냉동식품", "냉동", 90, null, "만두", "너겟", "피자", "아이스", "frozen", "ice cream", "nugget", "dumpling", "helado", "congelado", "sorvete", "paleta"),
        // ---- 수산물 ----
        r("수산물", "냉장", 2, null, "생선", "고등어", "연어", "갈치", "오징어", "새우", "fish", "salmon", "shrimp", "tilapia", "cod", "prawn",
            "pescado", "camarón", "camaron", "salmón", "peixe", "camarão", "camarao", "salmão", "tilápia", "मछली", "machli", "jhinga"),
        // ---- 실온 채소 ----
        r("채소", "실온", 30, null, "감자", "고구마", "마늘", "potato", "onion", "garlic", "papa", "cebolla", "ajo", "batata", "cebola", "alho", "आलू", "aloo", "प्याज", "pyaz", "लहसुन", "lahsun"),
        // ---- 냉장 채소 ----
        r("채소", "냉장", 5, null, "상추", "깻잎", "시금치", "샐러드", "버섯", "양파", "lettuce", "spinach", "salad", "mushroom", "cilantro", "herbs",
            "lechuga", "espinaca", "champiñón", "champinon", "alface", "espinafre", "cogumelo", "coentro", "पालक", "palak", "धनिया", "dhaniya", "methi"),
        r("채소", "냉장", 7, null, "토마토", "오이", "브로콜리", "파프리카", "tomato", "cucumber", "broccoli", "pepper", "zucchini",
            "tomate", "pepino", "brócoli", "brocoli", "chile", "calabacita", "nopal", "pimiento", "pimentão", "pimentao", "abobrinha",
            "टमाटर", "tamatar", "भिंडी", "bhindi", "शिमला मिर्च", "capsicum", "gobhi"),
        r("채소", "냉장", 21, null, "당근", "carrot", "zanahoria", "cenoura", "गाजर", "gajar"),
        // ---- 과일 ----
        r("과일", "냉장", 3, null, "딸기", "블루베리", "strawberr", "blueberr", "raspberr", "berries", "fresa", "frambuesa", "morango", "amora"),
        r("과일", "실온", 5, null, "바나나", "banana", "plátano", "platano", "केला", "kela"),
        r("과일", "실온", 4, null, "아보카도", "avocado", "aguacate", "abacate"),
        r("과일", "실온", 5, null, "망고", "mango", "manga", "आम", "aam"),
        r("과일", "냉장", 14, null, "사과", "배", "포도", "오렌지", "귤", "레몬", "apple", "orange", "grape", "lemon", "lime", "pear",
            "manzana", "naranja", "uva", "limón", "limon", "pera", "maçã", "maca", "laranja", "limão", "सेब", "seb", "संतरा", "santra", "अंगूर", "angoor"),
        // ---- 빵 ----
        r("베이커리", "실온", 7, null, "또띠아", "tortilla"),
        r("베이커리", "실온", 4, null, "식빵", "빵", "케이크", "bread", "bagel", "bun", "muffin", "cake", "pan ", "bolillo", "concha", "pão", "pao", "bolo", "pav", "ब्रेड", "bread"),
        // ---- 소스·양념 (개봉 후 30일) ----
        r("가공식품", "실온", 180, 30, "케첩", "마요", "소스", "드레싱", "잼", "ketchup", "mayo", "sauce", "dressing", "jam", "salsa", "mayonesa", "molho", "maionese", "geleia", "chutney", "अचार", "achaar", "pickle"),
        // ---- 실온 가공식품 ----
        r("가공식품", "실온", 180, 2, "통조림", "참치", "canned", "tuna", "atún", "atun", "enlatado", "lata", "atum"),
        r("가공식품", "실온", 180, null, "라면", "햇반", "김", "쌀", "rice", "pasta", "noodle", "ramen", "cereal", "flour", "sugar", "oats", "beans",
            "arroz", "frijol", "fideo", "harina", "azúcar", "azucar", "avena", "feijão", "feijao", "macarrão", "macarrao", "farinha", "açúcar", "acucar", "aveia",
            "चावल", "chawal", "दाल", "dal", "आटा", "atta", "maggi", "poha", "suji")
    )

    private val LATIN_OR_DEVANAGARI = Regex("""[A-Za-zÀ-ɏऀ-ॿ]""")

    // 영어 등은 단어 시작에서만 맞춘다 (pear가 spear에, res가 fresh에 걸리지 않게). 한국어는 글자 포함으로.
    private fun matches(lower: String, keyword: String): Boolean {
        val kw = keyword.lowercase()
        if (!LATIN_OR_DEVANAGARI.containsMatchIn(kw)) return lower.contains(kw)
        val padded = " $lower "
        var idx = padded.indexOf(kw.trimEnd())
        while (idx >= 0) {
            val before = padded[idx - 1]
            if (!before.isLetter()) {
                // 끝이 공백으로 끝나는 키워드("pan ", "col ")는 단어 전체가 같아야 한다
                if (!kw.endsWith(" ") || !padded[idx + kw.trimEnd().length].isLetter()) return true
            }
            idx = padded.indexOf(kw.trimEnd(), idx + 1)
        }
        return false
    }

    fun find(name: String): Rule? {
        val lower = name.lowercase()
        return RULES.firstOrNull { rule -> rule.keywords.any { matches(lower, it) } }
    }
}
