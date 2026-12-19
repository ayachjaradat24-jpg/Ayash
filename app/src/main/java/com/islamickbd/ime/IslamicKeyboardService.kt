package com.islamickbd.ime

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.islamickbd.ime.data.FatwaRepository
import com.islamickbd.ime.data.HadithApiClient
import com.islamickbd.ime.data.KeyboardPreferences
import com.islamickbd.ime.data.QuranRepository
import com.islamickbd.ime.ui.SearchResultAdapter
import com.islamickbd.ime.ui.SearchResultItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class IslamicKeyboardService : InputMethodService() {

    enum class SearchMode { NONE, QURAN, HADITH, FATWA }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var searchJob: Job? = null

    private lateinit var prefs: KeyboardPreferences
    private lateinit var quranRepo: QuranRepository
    private lateinit var fatwaRepo: FatwaRepository
    private lateinit var adapter: SearchResultAdapter

    private lateinit var rootView: View
    private lateinit var ivBg: ImageView
    private lateinit var bgScrim: View
    private lateinit var keysContainer: LinearLayout
    private lateinit var searchPanel: LinearLayout
    private lateinit var etSearch: EditText
    private lateinit var tvStatus: TextView
    private lateinit var btnAyah: Button
    private lateinit var btnHadith: Button
    private lateinit var btnFatwa: Button

    private var isArabic = true
    private var isShifted = false
    private var currentMode = SearchMode.NONE

    private val arabicRows = listOf(
        listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "د"),
        listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"),
        listOf("SHIFT", "ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز", "ظ", "DEL"),
        listOf("LANG", "،", "SPACE", ".", "ENTER")
    )

    private val englishRows = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "DEL"),
        listOf("LANG", ",", "SPACE", ".", "ENTER")
    )

    override fun onCreate() {
        super.onCreate()
        prefs = KeyboardPreferences(this)
        quranRepo = QuranRepository(this)
        fatwaRepo = FatwaRepository()
    }

    override fun onCreateInputView(): View {
        rootView = layoutInflater.inflate(R.layout.keyboard_view, null)
        ivBg = rootView.findViewById(R.id.ivKeyboardBackground)
        bgScrim = rootView.findViewById(R.id.viewBgScrim)
        keysContainer = rootView.findViewById(R.id.keysContainer)
        searchPanel = rootView.findViewById(R.id.searchPanel)
        etSearch = rootView.findViewById(R.id.etSearchQuery)
        tvStatus = rootView.findViewById(R.id.tvSearchStatus)
        btnAyah = rootView.findViewById(R.id.btnAyah)
        btnHadith = rootView.findViewById(R.id.btnHadith)
        btnFatwa = rootView.findViewById(R.id.btnFatwa)

        setupRecyclerView()
        setupToolbarActions()
        applyThemeAndBackground()
        buildKeyboardRows()
        return rootView
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        applyThemeAndBackground()
        buildKeyboardRows()
    }

    private fun setupRecyclerView() {
        val rv = rootView.findViewById<RecyclerView>(R.id.rvResults)
        adapter = SearchResultAdapter { selected ->
            // إدراج النص في أي تطبيق خارجي بسلاسة عبر commitText
            currentInputConnection?.commitText(selected.insertText + " ", 1)
            setSearchMode(SearchMode.NONE)
        }
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter
    }

    private fun setupToolbarActions() {
        btnAyah.setOnClickListener { setSearchMode(SearchMode.QURAN) }
        btnHadith.setOnClickListener { setSearchMode(SearchMode.HADITH) }
        btnFatwa.setOnClickListener { setSearchMode(SearchMode.FATWA) }

        rootView.findViewById<Button>(R.id.btnBackToKeyboard).setOnClickListener {
            setSearchMode(SearchMode.NONE)
        }
        rootView.findViewById<ImageButton>(R.id.btnClearQuery).setOnClickListener {
            etSearch.setText("")
        }
        rootView.findViewById<ImageButton>(R.id.btnOpenSettings).setOnClickListener {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (currentMode != SearchMode.NONE) {
                    performSearch(s?.toString().orEmpty())
                }
            }
        })
    }

    private fun setSearchMode(mode: SearchMode) {
        currentMode = mode
        updateToolbarStyles()

        if (mode == SearchMode.NONE) {
            searchPanel.visibility = View.GONE
            etSearch.setText("")
            return
        }

        // نُبقي المفاتيح ظاهرة أسفل لوحة البحث ليتمكن المستخدم من الكتابة داخل البحث
        searchPanel.visibility = View.VISIBLE
        etSearch.setText("")
        etSearch.hint = when (mode) {
            SearchMode.QURAN -> "ابحث في القرآن الكريم بدون تشكيل..."
            SearchMode.HADITH -> "ابحث في الأحاديث (الدرر السنية)..."
            SearchMode.FATWA -> "ابحث في الفتاوى الشرعية..."
            SearchMode.NONE -> ""
        }
        performSearch("")
    }

    private fun updateToolbarStyles() {
        val pairs = listOf(
            btnAyah to (currentMode == SearchMode.QURAN),
            btnHadith to (currentMode == SearchMode.HADITH),
            btnFatwa to (currentMode == SearchMode.FATWA)
        )
        pairs.forEach { (btn, active) ->
            btn.setBackgroundResource(if (active) R.drawable.toolbar_btn_active else R.drawable.toolbar_btn_bg)
            btn.setTextColor(if (active) Color.WHITE else Color.parseColor("#0E6245"))
        }
    }

    private fun performSearch(query: String) {
        searchJob?.cancel()
        searchJob = serviceScope.launch {
            tvStatus.visibility = View.VISIBLE
            tvStatus.text = "جاري البحث..."

            when (currentMode) {
                SearchMode.QURAN -> {
                    val items = withContext(Dispatchers.IO) {
                        quranRepo.search(query).map { ayah ->
                            SearchResultItem(
                                title = "﴿${ayah.text}﴾",
                                meta = "سورة ${ayah.surah} · آية ${ayah.ayahNumber}",
                                insertText = "﴿${ayah.text}﴾ [${ayah.surah}: ${ayah.ayahNumber}]"
                            )
                        }
                    }
                    adapter.submitList(items)
                    tvStatus.text = if (items.isEmpty()) "لا توجد آيات مطابقة" else "${items.size} آية (بدون اتصال)"
                }

                SearchMode.HADITH -> {
                    delay(350) // Debounce لتخفيف الضغط على الشبكة
                    val items = withContext(Dispatchers.IO) {
                        HadithApiClient.searchHadith(query).map { h ->
                            SearchResultItem(
                                title = h.text,
                                meta = "الحكم: ${h.grade} · ${h.source}",
                                insertText = "«${h.text}» [${h.source} - ${h.grade}]"
                            )
                        }
                    }
                    adapter.submitList(items)
                    tvStatus.text = if (items.isEmpty()) "تعذر العثور على أحاديث" else "${items.size} حديث"
                }

                SearchMode.FATWA -> {
                    delay(300)
                    val items = withContext(Dispatchers.IO) {
                        fatwaRepo.search(query).map { f ->
                            SearchResultItem(
                                title = f.question,
                                meta = "${f.source} · اضغط لإدراج الملخص والرابط",
                                insertText = "${f.question}\n${f.summary}\n${f.url}"
                            )
                        }
                    }
                    adapter.submitList(items)
                    tvStatus.text = if (items.isEmpty()) "لا توجد نتائج" else "${items.size} فتوى مرجعية"
                }

                SearchMode.NONE -> Unit
            }
        }
    }

    private fun applyThemeAndBackground() {
        val imageUri = prefs.getBackgroundImageUri()
        if (!imageUri.isNullOrEmpty()) {
            try {
                ivBg.setImageURI(Uri.parse(imageUri))
                bgScrim.visibility = View.VISIBLE
                return
            } catch (_: Exception) {
                // fallback إلى التدرج
            }
        }

        ivBg.setImageDrawable(null)
        bgScrim.visibility = View.GONE
        val gradientColors = when (prefs.getBackgroundPreset()) {
            "emerald" -> intArrayOf(Color.parseColor("#0D4A36"), Color.parseColor("#072A1E"))
            "night" -> intArrayOf(Color.parseColor("#1B263B"), Color.parseColor("#0D1B2A"))
            else -> intArrayOf(Color.parseColor("#E6EAE7"), Color.parseColor("#DCE2DE"))
        }
        rootView.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            gradientColors
        )
    }

    private fun buildKeyboardRows() {
        keysContainer.removeAllViews()
        val isSamsung = prefs.getStyle() == "samsung"
        val keyHeightPx = dp(if (currentMode != SearchMode.NONE) 38 else 46)
        val rows = if (isArabic) arabicRows else englishRows

        rows.forEach { row ->
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(if (isSamsung) 6 else 5)
                }
            }

            row.forEach { rawKey ->
                val weight = when (rawKey) {
                    "SPACE" -> 4.2f
                    "ENTER", "SHIFT", "DEL", "LANG" -> 1.45f
                    else -> 1f
                }

                val btn = Button(this).apply {
                    isAllCaps = false
                    gravity = Gravity.CENTER
                    setPadding(0, 0, 0, 0)
                    minimumWidth = 0
                    minWidth = 0
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, if (rawKey.length > 2) 12f else 17f)
                    setTextColor(Color.parseColor("#141A18"))
                    setBackgroundResource(
                        if (isSamsung) R.drawable.key_bg_samsung else R.drawable.key_bg_iphone
                    )
                    text = formatKeyLabel(rawKey)
                    layoutParams = LinearLayout.LayoutParams(0, keyHeightPx, weight).apply {
                        marginStart = dp(2)
                        marginEnd = dp(2)
                    }
                    setOnClickListener { handleKeyPress(rawKey) }
                }
                rowLayout.addView(btn)
            }
            keysContainer.addView(rowLayout)
        }
    }

    private fun formatKeyLabel(key: String): String = when (key) {
        "SPACE" -> if (isArabic) "مسافة" else "space"
        "DEL" -> "⌫"
        "ENTER" -> "↵"
        "SHIFT" -> if (isShifted) "⇧" else "⇪"
        "LANG" -> if (isArabic) "EN" else "ع"
        else -> if (!isArabic && isShifted) key.uppercase() else key
    }

    private fun handleKeyPress(key: String) {
        when (key) {
            "LANG" -> {
                isArabic = !isArabic
                isShifted = false
                buildKeyboardRows()
            }
            "SHIFT" -> {
                isShifted = !isShifted
                buildKeyboardRows()
            }
            "DEL" -> {
                if (currentMode != SearchMode.NONE) {
                    val text = etSearch.text.toString()
                    if (text.isNotEmpty()) etSearch.setText(text.dropLast(1))
                } else {
                    currentInputConnection?.deleteSurroundingText(1, 0)
                }
            }
            "SPACE" -> emitText(" ")
            "ENTER" -> {
                if (currentMode != SearchMode.NONE) {
                    performSearch(etSearch.text.toString())
                } else {
                    currentInputConnection?.sendKeyEvent(
                        KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER)
                    )
                }
            }
            else -> {
                val out = if (!isArabic && isShifted) key.uppercase() else key
                emitText(out)
                if (!isArabic && isShifted) {
                    isShifted = false
                    buildKeyboardRows()
                }
            }
        }
    }

    private fun emitText(value: String) {
        if (currentMode != SearchMode.NONE) {
            etSearch.append(value)
        } else {
            currentInputConnection?.commitText(value, 1)
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}