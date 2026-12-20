package id.kuncimatematika

import android.animation.ObjectAnimator
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.window.OnBackInvokedDispatcher

class LockActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var tvQuestion: TextView
    private lateinit var tvAnswer: TextView
    private lateinit var tvMsg: TextView
    private lateinit var dots: LinearLayout
    private lateinit var card: View
    private val keys = mutableListOf<View>()

    private var question = Question("", 0)
    private var input = ""
    private var step = 0
    private var wrongInRow = 0
    private var startedAt = 0L

    private val handler = Handler(Looper.getMainLooper())
    private val waitTicker = object : Runnable {
        override fun run() {
            updateWait()
            handler.postDelayed(this, 250)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        if (!prefs.locked) { finish(); return }
        recordAutoShown(intent)
        Diag.log(this, "Layar soal dibuka (${if (savedInstanceState != null) "dipulihkan" else "baru"})")

        setContentView(R.layout.activity_lock)
        tvQuestion = findViewById(R.id.question)
        tvAnswer = findViewById(R.id.answer)
        tvMsg = findViewById(R.id.message)
        dots = findViewById(R.id.dots)
        card = findViewById(R.id.card)
        val pad = findViewById<LinearLayout>(R.id.pad)
        pad.post { buildKeypad(pad); updateWait() }
        findViewById<View>(R.id.emergency).setOnClickListener { emergency() }

        if (savedInstanceState != null) {
            question = Question(
                savedInstanceState.getString("qText", ""),
                savedInstanceState.getInt("qAnswer")
            )
            input = savedInstanceState.getString("input", "")
            step = savedInstanceState.getInt("step")
            wrongInRow = savedInstanceState.getInt("wrongInRow")
            startedAt = savedInstanceState.getLong("startedAt")
        }
        if (question.text.isEmpty()) {
            question = QuestionGenerator.next(prefs.level)
            startedAt = System.currentTimeMillis()
        }

        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT
            ) { setMsg(getString(R.string.msg_back), MsgType.INFO) }
        }
        render()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        recordAutoShown(intent)
    }

    /** Bukti bahwa sistem (termasuk MIUI) mengizinkan layar soal dibuka dari latar belakang. */
    private fun recordAutoShown(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_FROM_BACKGROUND, false) == true) {
            prefs.lastAutoShown = System.currentTimeMillis()
        }
    }

    @Deprecated("Dipakai hanya di bawah Android 13")
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        setMsg(getString(R.string.msg_back), MsgType.INFO)
    }

    override fun onResume() {
        super.onResume()
        Diag.log(this, "Layar soal tampil (onResume)")
        if (!prefs.locked) { finish(); return }
        handler.post(waitTicker)
    }

    override fun onPause() {
        handler.removeCallbacks(waitTicker)
        Diag.log(this, "Layar soal tertutup/terjeda (onPause), finishing=$isFinishing, terkunci=${prefs.locked}")
        super.onPause()
    }

    override fun onStop() {
        Diag.log(this, "Layar soal tidak terlihat (onStop), finishing=$isFinishing")
        super.onStop()
    }

    override fun onDestroy() {
        Diag.log(this, "Layar soal dihancurkan (onDestroy), finishing=$isFinishing")
        super.onDestroy()
    }

    /** Fokus hilang tanpa onPause = ada jendela lain (mis. milik MIUI) menutupi layar soal. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        Diag.log(this, if (hasFocus) "Fokus kembali ke layar soal" else "Fokus hilang dari layar soal")
    }

    /** Dipanggil saat pengguna menekan Home/Recents. Mode ketat memunculkan layar kunci lagi. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        Diag.log(this, "Pengguna menekan Home/Recents")
        if (prefs.locked && prefs.strict && System.currentTimeMillis() >= prefs.emergencyUntil) {
            handler.postDelayed({ if (prefs.locked) launch(applicationContext) }, 400)
        }
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("qText", question.text)
        out.putInt("qAnswer", question.answer)
        out.putString("input", input)
        out.putInt("step", step)
        out.putInt("wrongInRow", wrongInRow)
        out.putLong("startedAt", startedAt)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> press(('0' + (keyCode - KeyEvent.KEYCODE_0)).toString())
            KeyEvent.KEYCODE_DEL -> press(DEL)
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> press(OK)
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    // ---------- Keypad ----------

    private fun buildKeypad(pad: LinearLayout) {
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(DEL, "0", OK))
        if (keys.isNotEmpty()) return
        val gap = dp(8)
        // 4 baris tombol harus muat di tinggi yang tersedia; maks 64dp, min 44dp (target sentuh).
        val avail = pad.height - pad.paddingTop - pad.paddingBottom
        val h = ((avail / 4) - gap).coerceIn(dp(44), dp(64))
        for (row in rows) {
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (k in row) {
                val v: View = when (k) {
                    DEL -> icon(R.drawable.ic_backspace, R.drawable.bg_key, getString(R.string.key_del))
                    OK -> icon(R.drawable.ic_check, R.drawable.bg_key_ok, getString(R.string.key_ok))
                    else -> TextView(this).apply {
                        text = k
                        textSize = 28f
                        setTextColor(getColor(R.color.ink))
                        gravity = Gravity.CENTER
                        setBackgroundResource(R.drawable.bg_key)
                    }
                }
                v.isClickable = true
                v.isFocusable = true
                v.setOnClickListener { press(k) }
                line.addView(v, LinearLayout.LayoutParams(0, h, 1f).apply { setMargins(gap, gap / 2, gap, gap / 2) })
                keys += v
            }
            pad.addView(line, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun icon(res: Int, bg: Int, desc: String) = ImageView(this).apply {
        setImageResource(res)
        setBackgroundResource(bg)
        scaleType = ImageView.ScaleType.CENTER
        contentDescription = desc
    }

    private fun press(k: String) {
        if (System.currentTimeMillis() < prefs.waitUntil) return
        when (k) {
            DEL -> input = input.dropLast(1)
            OK -> { submit(); return }
            else -> if (input.length < MAX_LEN) input = (if (input == "0") "" else input) + k
        }
        setMsg("", MsgType.INFO)
        render()
    }

    private fun submit() {
        val value = input.toIntOrNull()
        if (value == null) { setMsg(getString(R.string.msg_empty), MsgType.INFO); return }

        if (value == question.answer) {
            prefs.right += 1
            wrongInRow = 0
            step += 1
            if (step >= prefs.count) { unlock(); return }
            setMsg(getString(R.string.msg_next), MsgType.OK)
            newQuestion()
            return
        }

        prefs.wrong += 1
        wrongInRow += 1
        Diag.log(this, "Jawaban salah ke-$wrongInRow")
        shake()
        if (wrongInRow >= MAX_WRONG) {
            prefs.waitUntil = System.currentTimeMillis() + WAIT_MS
            wrongInRow = 0
            step = 0
            newQuestion()
            updateWait()
        } else {
            input = ""
            render()
            setMsg(getString(R.string.msg_wrong, MAX_WRONG - wrongInRow), MsgType.BAD)
        }
    }

    private fun newQuestion() {
        question = QuestionGenerator.next(prefs.level)
        input = ""
        render()
    }

    private fun updateWait() {
        val left = prefs.waitUntil - System.currentTimeMillis()
        val waiting = left > 0
        keys.forEach { it.isEnabled = !waiting; it.alpha = if (waiting) 0.35f else 1f }
        if (waiting) {
            setMsg(getString(R.string.msg_wait, ((left + 999) / 1000).toInt()), MsgType.BAD)
        } else if (tvMsg.tag == WAIT_TAG) {
            setMsg(getString(R.string.msg_retry), MsgType.INFO)
        }
        tvMsg.tag = if (waiting) WAIT_TAG else null
    }

    private fun unlock() {
        Diag.log(this, "Jawaban benar: terbuka")
        prefs.locked = false
        prefs.opens += 1
        val km = getSystemService(KeyguardManager::class.java)
        if (km.isKeyguardLocked) {
            // Kunci sistem (PIN/pola) tetap berlaku di bawah aplikasi ini.
            km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = finish()
                override fun onDismissCancelled() = finish()
                override fun onDismissError() = finish()
            })
        } else {
            finish()
        }
    }

    /**
     * Membuka dialer 112 dan menangguhkan mode ketat 2 menit. Selama itu LockService
     * mengawasi layar depan: dialer dan layar panggilan boleh tampil, tetapi begitu pengguna
     * menekan Home/Recents dan aplikasi lain tampil, layar soal langsung dibuka lagi.
     */
    private fun emergency() {
        Diag.log(this, "Tombol darurat ditekan")
        if (!Foreground.hasUsageAccess(this)) {
            Toast.makeText(this, R.string.emerg_need_usage, Toast.LENGTH_LONG).show()
            Diag.log(this, "Mode darurat: izin Akses data penggunaan belum diberikan")
        }
        prefs.emergencyUntil = System.currentTimeMillis() + 120_000
        LockService.watchEmergency(this)
        runCatching {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    // ---------- Tampilan ----------

    private fun render() {
        tvQuestion.text = getString(R.string.question_fmt, question.text)
        tvAnswer.text = input.ifEmpty { "?" }
        tvAnswer.alpha = if (input.isEmpty()) 0.35f else 1f
        dots.removeAllViews()
        dots.visibility = if (prefs.count > 1) View.VISIBLE else View.GONE
        for (i in 0 until prefs.count) {
            val d = View(this)
            d.setBackgroundResource(
                when {
                    i < step -> R.drawable.dot_done
                    i == step -> R.drawable.dot_now
                    else -> R.drawable.dot_todo
                }
            )
            dots.addView(d, LinearLayout.LayoutParams(dp(10), dp(10)).apply { setMargins(dp(4), 0, dp(4), 0) })
        }
    }

    private enum class MsgType { INFO, OK, BAD }

    private fun setMsg(text: String, type: MsgType) {
        tvMsg.text = text
        tvMsg.setTextColor(
            getColor(
                when (type) {
                    MsgType.INFO -> R.color.soft
                    MsgType.OK -> R.color.ok
                    MsgType.BAD -> R.color.bad
                }
            )
        )
    }

    private fun shake() {
        ObjectAnimator.ofFloat(card, View.TRANSLATION_X, 0f, -24f, 24f, -18f, 18f, -8f, 0f)
            .setDuration(400)
            .start()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val DEL = "del"
        private const val OK = "ok"
        private const val WAIT_TAG = "wait"
        private const val MAX_LEN = 2
        const val MAX_WRONG = 3
        const val WAIT_MS = 15_000L

        private const val EXTRA_FROM_BACKGROUND = "fromBackground"

        fun launch(context: Context, fromBackground: Boolean = false) {
            val i = Intent(context, LockActivity::class.java)
                .putExtra(EXTRA_FROM_BACKGROUND, fromBackground)
                .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
            runCatching { context.startActivity(i) }
        }
    }
}
