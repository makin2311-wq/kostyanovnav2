package ru.kostyanovna.game

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val frames = mutableListOf<Bitmap>()
    private lateinit var cat: ImageView
    private lateinit var status: TextView
    private lateinit var bubble: TextView
    private lateinit var moodBar: ProgressBar
    private lateinit var foodBar: ProgressBar
    private lateinit var energyBar: ProgressBar
    private lateinit var moodValue: TextView
    private lateinit var foodValue: TextView
    private lateinit var energyValue: TextView
    private lateinit var soundButton: TextView
    private var frameNow = -1
    private var mood = 76
    private var food = 72
    private var energy = 84
    private var sleeping = false
    private var soundOn = true
    private var player: MediaPlayer? = null

    private val idleTask = object : Runnable {
        override fun run() {
            if (!sleeping && soundOn && Random.nextInt(100) < 42) {
                say(listOf("Мяу?", "Эй, ты там!", "Погладить не забыл?", "Мр-р-р…").random())
                playSound(MEOW)
                setFrame(if (food < 25) 2 else 0)
            }
            handler.postDelayed(this, Random.nextLong(38_000L, 72_000L))
        }
    }

    private val needsTask = object : Runnable {
        override fun run() {
            if (!sleeping) {
                food = max(0, food - 2)
                energy = max(0, energy - 1)
                if (food < 20) mood = max(0, mood - 2)
            } else {
                energy = min(100, energy + 5)
                food = max(0, food - 1)
            }
            updateStats()
            updateStatus()
            handler.postDelayed(this, 60_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("cat_state", Context.MODE_PRIVATE)
        mood = prefs.getInt("mood", mood)
        food = prefs.getInt("food", food)
        energy = prefs.getInt("energy", energy)
        soundOn = prefs.getBoolean("sound", true)

        window.statusBarColor = Color.rgb(255, 239, 244)
        window.navigationBarColor = Color.rgb(255, 239, 244)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        loadFrames()
        buildScreen()
        showFrame(0)
        updateStats()
        updateStatus()
        startBreathing()
        handler.postDelayed(idleTask, 30_000L)
        handler.postDelayed(needsTask, 60_000L)
    }

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(24))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.rgb(255, 239, 245), Color.rgb(250, 231, 240))
            )
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(page)
        }
        setContentView(scroll)

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val heading = TextView(this).apply {
            text = "КОСТЯНОВНА"
            textSize = 23f
            letterSpacing = 0.06f
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            setTextColor(Color.rgb(116, 47, 77))
        }
        header.addView(heading, LinearLayout.LayoutParams(0, dp(48), 1f))
        soundButton = TextView(this).apply {
            textSize = 20f
            gravity = Gravity.CENTER
            background = pill(Color.WHITE)
            setOnClickListener {
                soundOn = !soundOn
                text = if (soundOn) "♫" else "×"
                getSharedPreferences("cat_state", 0).edit().putBoolean("sound", soundOn).apply()
                say(if (soundOn) "Звук включён" else "Тихий режим")
                if (!soundOn) stopSound()
            }
        }
        soundButton.text = if (soundOn) "♫" else "×"
        header.addView(soundButton, LinearLayout.LayoutParams(dp(48), dp(42)))
        page.addView(header)

        val sub = TextView(this).apply {
            text = "Твой домашний пушистый характер"
            textSize = 13f
            setTextColor(Color.rgb(157, 111, 132))
            setPadding(0, 0, 0, dp(12))
        }
        page.addView(sub)

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(14), dp(14), dp(14), dp(16))
            background = rounded(Color.WHITE, 30)
            elevation = dp(5).toFloat()
        }
        status = TextView(this).apply {
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(125, 59, 85))
        }
        hero.addView(status, LinearLayout.LayoutParams(-1, dp(28)))

        cat = ImageView(this).apply {
            contentDescription = "Кот Костянчикус"
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            setOnClickListener { pet() }
            setOnLongClickListener { play(); true }
        }
        hero.addView(cat, LinearLayout.LayoutParams(-1, dp(252)))

        bubble = TextView(this).apply {
            text = "Ну что, человек, чем займёмся?"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(116, 58, 82))
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded(Color.rgb(255, 239, 245), 22)
        }
        hero.addView(bubble, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(4)
        })
        page.addView(hero)

        val statsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(Color.WHITE, 24)
            elevation = dp(2).toFloat()
        }
        val statsTitle = TextView(this).apply {
            text = "СОСТОЯНИЕ КОСТЯНЧИКУСА"
            textSize = 12f
            letterSpacing = 0.08f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(157, 104, 128))
        }
        statsCard.addView(statsTitle)
        val moodRow = addStat(statsCard, "Настроение", Color.rgb(242, 119, 157))
        moodBar = moodRow.first; moodValue = moodRow.second
        val foodRow = addStat(statsCard, "Сытость", Color.rgb(242, 177, 91))
        foodBar = foodRow.first; foodValue = foodRow.second
        val energyRow = addStat(statsCard, "Энергия", Color.rgb(113, 174, 218))
        energyBar = energyRow.first; energyValue = energyRow.second
        page.addView(statsCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })

        val actionsTitle = TextView(this).apply {
            text = "ЧЕМ ПОРАДОВАТЬ КОТА"
            textSize = 12f
            letterSpacing = 0.08f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(157, 104, 128))
            setPadding(dp(2), dp(18), 0, dp(9))
        }
        page.addView(actionsTitle)

        addActionGrid(page,
            arrayOf("♡  Погладить", "🥣  Покормить", "✦  Поиграть", "☾  Уложить спать"),
            arrayOf({ pet() }, { feed() }, { play() }, { sleep() })
        )
        val hint = TextView(this).apply {
            text = "Коснись самого Костянчикуса — он тоже реагирует. Долгое нажатие запускает игру."
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(165, 126, 145))
            setPadding(dp(8), dp(12), dp(8), 0)
        }
        page.addView(hint)
    }

    private fun addStat(parent: LinearLayout, title: String, tint: Int): Pair<ProgressBar, TextView> {
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(2))
        }
        val label = TextView(this).apply {
            text = title
            textSize = 13f
            setTextColor(Color.rgb(105, 78, 91))
        }
        val value = TextView(this).apply {
            text = "0%"
            textSize = 12f
            gravity = Gravity.RIGHT
            setTextColor(Color.rgb(135, 91, 111))
        }
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        top.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(value, LinearLayout.LayoutParams(dp(42), -2))
        labels.addView(top)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = android.content.res.ColorStateList.valueOf(tint)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(247, 232, 239))
            progress = 50
        }
        labels.addView(bar, LinearLayout.LayoutParams(-1, dp(7)).apply { topMargin = dp(6) })
        line.addView(labels, LinearLayout.LayoutParams(-1, -2))
        parent.addView(line)
        return Pair(bar, value)
    }

    private fun addActionGrid(parent: LinearLayout, labels: Array<String>, actions: Array<() -> Unit>) {
        for (row in 0..1) {
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (col in 0..1) {
                val index = row * 2 + col
                val button = TextView(this).apply {
                    text = labels[index]
                    textSize = 14f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setTextColor(Color.rgb(119, 54, 82))
                    background = rounded(Color.WHITE, 20)
                    elevation = dp(2).toFloat()
                    setPadding(dp(8), dp(14), dp(8), dp(14))
                    setOnClickListener { actions[index].invoke() }
                }
                line.addView(button, LinearLayout.LayoutParams(0, dp(58), 1f).apply {
                    if (col == 0) marginEnd = dp(6) else marginStart = dp(6)
                    bottomMargin = dp(10)
                })
            }
            parent.addView(line)
        }
    }

    private fun pet() {
        if (sleeping) wake()
        mood = min(100, mood + 10)
        energy = max(0, energy - 1)
        showFrame(0)
        say("Мр-р-р… Вот это я понимаю, сервис!")
        playSound(PURR)
        bounce()
        updateAll()
    }

    private fun feed() {
        food = min(100, food + 30)
        mood = min(100, mood + 5)
        sleeping = false
        showFrame(1)
        say("Хрум-хрум. Вот теперь можно жить.")
        playSound(MEOW)
        bounce()
        updateAll()
    }

    private fun play() {
        if (sleeping) sleeping = false
        mood = min(100, mood + 16)
        food = max(0, food - 8)
        energy = max(0, energy - 13)
        showFrame(1)
        say("А ну-ка, догоняй!")
        playSound(MEOW)
        cat.animate().cancel()
        cat.animate().translationX(dp(18).toFloat()).setDuration(120)
            .withEndAction { cat.animate().translationX(0f).setDuration(180).start() }.start()
        updateAll()
    }

    private fun sleep() {
        sleeping = true
        energy = min(100, energy + 15)
        showFrame(4)
        say("Я не сплю. Я экономлю энергию…")
        playSound(PURR)
        updateAll()
    }

    private fun wake() {
        sleeping = false
        energy = min(100, energy + 3)
        showFrame(5)
        say("Я уже встал. Где завтрак?")
        playSound(MEOW)
        updateAll()
    }

    private fun updateAll() {
        updateStats()
        updateStatus()
        getSharedPreferences("cat_state", 0).edit()
            .putInt("mood", mood).putInt("food", food).putInt("energy", energy).apply()
    }

    private fun updateStats() {
        moodBar.progress = mood
        foodBar.progress = food
        energyBar.progress = energy
        moodValue.text = "$mood%"
        foodValue.text = "$food%"
        energyValue.text = "$energy%"
    }

    private fun updateStatus() {
        status.text = when {
            sleeping -> "Z z z  •  Костянчикус отдыхает"
            food < 20 -> "Костянчикус голоден. Срочно нужна миска!"
            energy < 18 -> "Котик устал и хочет отдохнуть"
            mood > 85 -> "Костянчикус доволен жизнью"
            mood < 25 -> "Костянчикус слегка обижен"
            else -> "Костянчикус наблюдает за тобой"
        }
    }

    private fun say(message: String) {
        if (::bubble.isInitialized) bubble.text = message
    }

    private fun loadFrames() {
        try {
            val atlas = BitmapFactory.decodeResource(resources, R.drawable.kostyanchikus_atlas)
            val w = atlas.width / 3
            val h = atlas.height / 2
            for (r in 0..1) for (c in 0..2) {
                frames.add(Bitmap.createBitmap(atlas, c * w, r * h, w, h))
            }
            atlas.recycle()
        } catch (_: Exception) { }
    }

    private fun showFrame(index: Int) {
        if (frames.isEmpty() || !::cat.isInitialized) return
        val safe = index.coerceIn(0, frames.lastIndex)
        if (safe == frameNow) return
        frameNow = safe
        cat.animate().cancel()
        cat.animate().alpha(0.25f).setDuration(90).withEndAction {
            cat.setImageBitmap(frames[safe])
            cat.animate().alpha(1f).setDuration(170).start()
        }.start()
    }

    private fun startBreathing() {
        if (!::cat.isInitialized) return
        cat.animate().cancel()
        cat.scaleX = 1f
        cat.scaleY = 1f
        cat.animate().scaleX(1.025f).scaleY(0.975f).translationY(-dp(5).toFloat())
            .setDuration(1500).setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction {
                cat.animate().scaleX(1f).scaleY(1f).translationY(0f)
                    .setDuration(1500).setInterpolator(AccelerateDecelerateInterpolator())
                    .withEndAction { startBreathing() }.start()
            }.start()
    }

    private fun bounce() {
        cat.animate().cancel()
        cat.animate().translationY(-dp(16).toFloat()).setDuration(130)
            .withEndAction {
                cat.animate().translationY(0f).setDuration(220).start()
                startBreathing()
            }.start()
    }

    private fun playSound(url: String) {
        if (!soundOn) return
        stopSound()
        try {
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                setDataSource(url)
                setOnPreparedListener { it.start() }
                setOnCompletionListener { it.release(); if (player === it) player = null }
                setOnErrorListener { mp, _, _ -> mp.release(); if (player === mp) player = null; true }
                prepareAsync()
            }
        } catch (_: Exception) { }
    }

    private fun stopSound() {
        try { player?.stop() } catch (_: Exception) { }
        try { player?.release() } catch (_: Exception) { }
        player = null
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun pill(color: Int) = rounded(color, 24).apply {
        setStroke(dp(1), Color.rgb(247, 218, 230))
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(idleTask)
        handler.removeCallbacks(needsTask)
        stopSound()
        getSharedPreferences("cat_state", 0).edit()
            .putInt("mood", mood).putInt("food", food).putInt("energy", energy).apply()
    }

    override fun onResume() {
        super.onResume()
        if (::cat.isInitialized) {
            handler.postDelayed(idleTask, 35_000L)
            handler.postDelayed(needsTask, 60_000L)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        stopSound()
        frames.forEach { if (!it.isRecycled) it.recycle() }
        super.onDestroy()
    }

    companion object {
        private const val MEOW = "https://sfxmint.com/dl/animal-cat-meow-46.mp3"
        private const val PURR = "https://sfxmint.com/dl/cat-purr-08.mp3"
    }
}
