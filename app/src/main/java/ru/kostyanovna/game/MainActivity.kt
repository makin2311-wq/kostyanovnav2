package ru.kostyanovna.game

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ImageView
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var cat: ImageView
    private val catFrames = mutableListOf<Bitmap>()
    private var currentFrame = -1
    private lateinit var moodText: TextView
    private lateinit var statsText: TextView
    private var mood = 72
    private var food = 68
    private var energy = 82
    private var sleeping = false
    private var voice: TextToSpeech? = null
    private val listenCode = 41
    private var readyToSpeak = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        voice = TextToSpeech(this, this)
        window.statusBarColor = android.graphics.Color.rgb(255, 226, 236)
        window.navigationBarColor = android.graphics.Color.rgb(255, 226, 236)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
            setBackgroundColor(android.graphics.Color.rgb(255, 239, 244))
        }
        val scroll = ScrollView(this).apply { addView(page) }
        setContentView(scroll)

        page.addView(TextView(this).apply {
            text = "КОТ КОСТЯНЧИКУС"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.rgb(150, 45, 80))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }, matchWrap())

        moodText = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.rgb(110, 50, 70))
            setPadding(0, dp(8), 0, dp(4))
        }
        page.addView(moodText, matchWrap())

        loadCatFrames()
        cat = ImageView(this).apply {
            contentDescription = "Кот Костянчикус"
            scaleType = ImageView.ScaleType.FIT_CENTER
            setOnClickListener { pet() }
        }
        page.addView(cat, LinearLayout.LayoutParams(-1, dp(270)).apply {
            topMargin = dp(6); bottomMargin = dp(6)
        })

        statsText = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.rgb(100, 54, 72))
            setPadding(0, dp(8), 0, dp(14))
        }
        page.addView(statsText, matchWrap())

        addActionRow(page, "Погладить", "Покормить", { pet() }, { feed() })
        addActionRow(page, "Поиграть", "Спать", { play() }, { sleep() })
        addActionRow(page, "Поговорить", "Разбудить", { listen() }, { wake() })
        page.addView(TextView(this).apply {
            text = "Коснись Костянчикуса или выбери действие — он отреагирует."
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.rgb(135, 90, 105))
            setPadding(0, dp(16), 0, 0)
        }, matchWrap())
        updateUi(0)
    }

    private fun addActionRow(parent: LinearLayout, left: String, right: String, a: () -> Unit, b: () -> Unit) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        row.addView(makeButton(left, a), LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(6); bottomMargin = dp(8) })
        row.addView(makeButton(right, b), LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(6); bottomMargin = dp(8) })
        parent.addView(row, matchWrap())
    }

    private fun makeButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 14f
        isAllCaps = false
        setTextColor(android.graphics.Color.rgb(112, 38, 67))
        setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.rgb(255, 203, 219)))
        setOnClickListener { action() }
    }

    private fun pet() {
        mood = min(100, mood + 9); energy = max(0, energy - 2)
        updateUi(1)
    }
    private fun feed() {
        food = min(100, food + 28); mood = min(100, mood + 5)
        updateUi(5)
    }
    private fun play() {
        mood = min(100, mood + 16); food = max(0, food - 12); energy = max(0, energy - 15)
        updateUi(1)
    }
    private fun sleep() {
        sleeping = true; energy = min(100, energy + 10)
        updateUi(4)
    }
    private fun wake() {
        sleeping = false; energy = min(100, energy + 5); mood = min(100, mood + 3)
        updateUi(0)
    }
    private fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Скажи что-нибудь Костянчикусу")
        }
        try { startActivityForResult(intent, listenCode) }
        catch (_: Exception) {
            moodText.text = "Распознавание речи недоступно на этом устройстве"
        }
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == listenCode && resultCode == Activity.RESULT_OK) {
            val words = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (words.isNotBlank()) {
                moodText.text = "Костянчикус услышал: «$words»"
                if (readyToSpeak) voice?.speak(words, TextToSpeech.QUEUE_FLUSH, null, "kostyanovna_echo")
                mood = min(100, mood + 4)
                updateStats()
            }
        }
    }

    private fun loadCatFrames() {
        val options = BitmapFactory.Options().apply { inScaled = false }
        val atlas = BitmapFactory.decodeResource(resources, R.drawable.kostyanchikus_atlas, options)
        val cellWidth = atlas.width / 3
        val cellHeight = atlas.height / 2
        for (row in 0..1) {
            for (column in 0..2) {
                catFrames.add(Bitmap.createBitmap(atlas, column * cellWidth, row * cellHeight, cellWidth, cellHeight))
            }
        }
        atlas.recycle()
    }

    private fun updateUi(sticker: Int) {
        val frame = when {
            sleeping -> 4
            food < 25 -> 2
            mood < 25 -> 3
            sticker in 0..5 -> sticker
            mood > 85 -> 5
            else -> 0
        }
        if (frame != currentFrame && catFrames.size == 6) {
            currentFrame = frame
            cat.animate().cancel()
            cat.animate().alpha(0f).setDuration(100).withEndAction {
                cat.setImageBitmap(catFrames[frame])
                cat.animate().alpha(1f).setDuration(180).start()
            }.start()
        }
        moodText.text = when {
            sleeping -> "Тсс… Костянчикус спит"
            food < 25 -> "Костянчикус проголодался"
            mood < 25 -> "Костянчикус чем-то недоволен"
            mood > 85 -> "Костянчикус доволен собой"
            else -> "Ну что, чем займёмся?"
        }
        updateStats()
    }

    private fun updateStats() {
        statsText.text = "Настроение: $mood/100     Сытость: $food/100\nЭнергия: $energy/100"
    }

    override fun onInit(status: Int) {
        readyToSpeak = status == TextToSpeech.SUCCESS
        if (readyToSpeak) voice?.language = Locale("ru", "RU")
    }
    override fun onDestroy() {
        voice?.stop(); voice?.shutdown(); catFrames.forEach { it.recycle() }; super.onDestroy()
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)
}
