package com.islamickbd.ime.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.islamickbd.ime.utils.ArabicNormalizer

data class QuranAyah(
    val surah: String,
    val surahNumber: Int,
    val ayahNumber: Int,
    val text: String,
    val keywords: String = ""
)

private data class IndexedAyah(
    val ayah: QuranAyah,
    val normalizedText: String
)

class QuranRepository(context: Context) {

    private val indexedAyahs: List<IndexedAyah> by lazy {
        val json = context.assets.open("quran.json").bufferedReader().use { it.readText() }
        val type = object : TypeToken<List<QuranAyah>>() {}.type
        val list: List<QuranAyah> = Gson().fromJson(json, type)
        list.map { ayah ->
            IndexedAyah(
                ayah = ayah,
                normalizedText = ArabicNormalizer.normalize("${ayah.text} ${ayah.surah} ${ayah.keywords}")
            )
        }
    }

    fun search(query: String): List<QuranAyah> {
        val normalizedQuery = ArabicNormalizer.normalize(query)
        if (normalizedQuery.isEmpty()) {
            return indexedAyahs.take(15).map { it.ayah }
        }
        return indexedAyahs
            .filter { it.normalizedText.contains(normalizedQuery) }
            .take(30)
            .map { it.ayah }
    }
}