package com.islamickbd.ime

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.islamickbd.ime.data.KeyboardPreferences

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: KeyboardPreferences

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            prefs.setBackgroundImageUri(uri.toString())
            Toast.makeText(this, "تم حفظ صورة الخلفية بنجاح", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = KeyboardPreferences(this)

        // 1. فتح إعدادات تفعيل لوحة المفاتيح
        findViewById<Button>(R.id.btnEnableKeyboard).setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }

        // 2. إظهار نافذة اختيار لوحة المفاتيح الافتراضية
        findViewById<Button>(R.id.btnSelectKeyboard).setOnClickListener {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }

        // 3. تبديل تصميم المفاتيح (Samsung / iPhone)
        val rgStyle = findViewById<RadioGroup>(R.id.rgKeyboardStyle)
        val rbSamsung = findViewById<RadioButton>(R.id.rbSamsung)
        val rbIphone = findViewById<RadioButton>(R.id.rbIphone)
        if (prefs.getStyle() == "iphone") rbIphone.isChecked = true else rbSamsung.isChecked = true

        rgStyle.setOnCheckedChangeListener { _, checkedId ->
            prefs.setStyle(if (checkedId == R.id.rbIphone) "iphone" else "samsung")
            Toast.makeText(this, "تم تحديث تصميم المفاتيح", Toast.LENGTH_SHORT).show()
        }

        // 4. ألوان وتدرجات الخلفية
        findViewById<Button>(R.id.btnPresetLight).setOnClickListener {
            prefs.setBackgroundPreset("light")
            Toast.makeText(this, "تم اختيار الخلفية الفاتحة", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnPresetEmerald).setOnClickListener {
            prefs.setBackgroundPreset("emerald")
            Toast.makeText(this, "تم اختيار التدرج الزمردي", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnPresetNight).setOnClickListener {
            prefs.setBackgroundPreset("night")
            Toast.makeText(this, "تم اختيار التدرج الليلي", Toast.LENGTH_SHORT).show()
        }

        // 5. اختيار صورة خلفية مخصصة من المعرض
        findViewById<Button>(R.id.btnPickImage).setOnClickListener {
            pickImageLauncher.launch(arrayOf("image/*"))
        }
    }
}