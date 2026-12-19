package com.islamickbd.ime.utils

object ArabicNormalizer {

    private val TASHKEEL_REGEX = Regex(
        "[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06DC\u06DF-\u06E8\u06EA-\u06ED\u0640]"
    )

    fun normalize(input: String): String {
        return input
            .replace(TASHKEEL_REGEX, "")
            .replace(Regex("[أإآٱ]"), "ا")
            .replace("ة", "ه")
            .replace("ى", "ي")
            .replace("ؤ", "و")
            .replace("ئ", "ي")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
