package com.islamickbd.ime.data

import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class DorarResponse(
    @SerializedName("ahadith") val ahadith: DorarAhadith?
)

data class DorarAhadith(
    @SerializedName("result") val result: String?
)

data class HadithResult(
    val text: String,
    val source: String,
    val grade: String
)

interface DorarApi {
    @GET("dorar_api.json")
    suspend fun search(@Query("skey") keyword: String): DorarResponse
}

object HadithApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private val api: DorarApi = Retrofit.Builder()
        .baseUrl("https://dorar.net/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(DorarApi::class.java)

    suspend fun searchHadith(query: String): List<HadithResult> {
        val keyword = query.trim().ifEmpty { "انما الاعمال بالنيات" }
        return try {
            val html = api.search(keyword).ahadith?.result.orEmpty()
            parseDorarHtml(html)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseDorarHtml(html: String): List<HadithResult> {
        val results = mutableListOf<HadithResult>()
        val blockRegex = Regex(
            """<div class="hadith"[^>]*>(.*?)</div>\s*<div class="hadith-info"[^>]*>(.*?)</div>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
        val sourceRegex = Regex("""المصدر\s*:?\s*</span>\s*([^<]+)""")
        val gradeRegex = Regex("""خلاصة حكم المحدث\s*:?\s*</span>\s*([^<]+)""")

        blockRegex.findAll(html).take(15).forEach { match ->
            val cleanText = stripHtml(match.groupValues[1]).replace(Regex("""^\d+\s*-\s*"""), "")
            val info = match.groupValues[2]
            val source = sourceRegex.find(info)?.groupValues?.get(1)?.let(::stripHtml) ?: "الدرر السنية"
            val grade = gradeRegex.find(info)?.groupValues?.get(1)?.let(::stripHtml) ?: "انظر المصدر"
            if (cleanText.isNotEmpty()) {
                results.add(HadithResult(cleanText, source, grade))
            }
        }
        return results
    }

    private fun stripHtml(raw: String): String =
        raw.replace(Regex("<[^>]*>"), " ")
            .replace("&nbsp;", " ")
            .replace("&quot;", "\"")
            .replace(Regex("""\s+"""), " ")
            .trim()
}
