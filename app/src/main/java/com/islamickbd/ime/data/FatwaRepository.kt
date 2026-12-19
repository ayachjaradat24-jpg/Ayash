package com.islamickbd.ime.data

import com.islamickbd.ime.utils.ArabicNormalizer
import java.net.URLEncoder

data class FatwaResult(
    val question: String,
    val summary: String,
    val source: String,
    val url: String
)

class FatwaRepository {

    private val localIndex = listOf(
        FatwaResult(
            "حكم الجمع بين الصلاتين للمسافر",
            "يجوز للمسافر جمع الظهر مع العصر والمغرب مع العشاء جمع تقديم أو تأخير.",
            "إسلام سؤال وجواب",
            "https://islamqa.info/ar/answers/20165"
        ),
        FatwaResult(
            "حكم قراءة القرآن من الهاتف بدون وضوء",
            "يجوز عند جمهور العلماء لأن الهاتف لا يأخذ حكم المصحف الورقي.",
            "إسلام ويب",
            "https://www.islamweb.net/ar/fatwa/125537"
        ),
        FatwaResult(
            "كيفية حساب زكاة المال",
            "تجب بنسبة 2.5% إذا بلغ المال النصاب وحال عليه حول هجري كامل.",
            "إسلام سؤال وجواب",
            "https://islamqa.info/ar/answers/93414"
        )
    )

    fun search(query: String): List<FatwaResult> {
        val norm = ArabicNormalizer.normalize(query)
        if (norm.isEmpty()) return localIndex

        val matches = localIndex.filter {
            ArabicNormalizer.normalize("${it.question} ${it.summary}").contains(norm)
        }.toMutableList()

        // إضافة روابط بحث مباشرة لموقعي إسلام سؤال وجواب وإسلام ويب
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        matches.add(
            FatwaResult(
                "بحث مباشر عن: $query",
                "افتح نتائج البحث في موقع إسلام سؤال وجواب.",
                "إسلام سؤال وجواب",
                "https://islamqa.info/ar/search?q=$encoded"
            )
        )
        matches.add(
            FatwaResult(
                "بحث مباشر عن: $query",
                "افتح نتائج الفتاوى في موقع إسلام ويب.",
                "إسلام ويب",
                "https://www.islamweb.net/ar/fatwas/?search=$encoded"
            )
        )
        return matches
    }
}