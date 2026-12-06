package com.iosstyle.keyboard

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View

enum class KType { CHAR, SHIFT, DELETE, MODE_NUM, MODE_ABC, MODE_SYM, GLOBE, SPACE, RETURN, SPACER }

class Key(val label: String, val type: KType = KType.CHAR, val weight: Float = 1f) {
    val rect = RectF()
}

class KeyboardView(context: Context, private val listener: Listener) : View(context) {

    interface Listener {
        fun onPress(key: Key)
        fun onKey(key: Key)
        fun onLongPress(key: Key)
    }

    companion object {
        const val LETTERS = 0
        const val NUMBERS = 1
        const val SYMBOLS = 2
    }

    private var mode = LETTERS
    private var shift = 0 // 0 tắt, 1 bật 1 lần, 2 caps lock
    private var returnLabel = "return"
    private var returnBlue = false
    private var vi = true
    private var longHandled = false
    private var rows: List<List<Key>> = emptyList()
    private var pressedKey: Key? = null
    private val handler = Handler(Looper.getMainLooper())

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private val topPad = dp(46f)
    private val keyH = dp(43f)
    private val vGap = dp(11f)
    private val hGap = dp(5.5f)
    private val side = dp(3f)
    private val bottomPad = dp(6f)
    private val radius = dp(5f)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private val repeat = object : Runnable {
        override fun run() {
            val k = pressedKey
            if (k != null && k.type == KType.DELETE) {
                listener.onKey(k)
                handler.postDelayed(this, 50)
            }
        }
    }

    private val longRunnable = Runnable {
        val k = pressedKey
        if (k != null && k.type == KType.GLOBE) {
            longHandled = true
            listener.onLongPress(k)
        }
    }

    init { buildRows() }

    // ---------- API ----------
    fun setMode(m: Int) { mode = m; rebuild() }
    fun setShift(s: Int) { if (shift != s) { shift = s; rebuild() } }
    fun setLanguage(isVi: Boolean) { vi = isVi; rebuild() }
    fun setReturn(label: String, blue: Boolean) { returnLabel = label; returnBlue = blue; rebuild() }

    private fun rebuild() { buildRows(); layoutKeys(); invalidate() }

    // ---------- Layout ----------
    private fun buildRows() {
        fun l(s: String) = s.map { Key(if (shift != 0) it.uppercase() else it.toString()) }
        fun c(s: String) = s.map { Key(it.toString()) }
        fun spacer() = Key("", KType.SPACER, 0.5f)
        val spaceLabel = if (vi) "Tiếng Việt" else "English"
        val r = mutableListOf<List<Key>>()
        when (mode) {
            LETTERS -> {
                r += l("qwertyuiop")
                r += listOf(spacer()) + l("asdfghjkl") + spacer()
                r += listOf(Key("", KType.SHIFT, 0f)) + l("zxcvbnm") + Key("", KType.DELETE, 0f)
                r += listOf(
                    Key("123", KType.MODE_NUM, 1.3f), Key("", KType.GLOBE, 1.3f),
                    Key(spaceLabel, KType.SPACE, 0f), Key(returnLabel, KType.RETURN, 2.2f)
                )
            }
            NUMBERS -> {
                r += c("1234567890")
                r += c("-/:;()\$&@\"")
                r += listOf(Key("#+=", KType.MODE_SYM, 0f)) + c(".,?!'") + Key("", KType.DELETE, 0f)
                r += listOf(
                    Key("ABC", KType.MODE_ABC, 1.3f), Key("", KType.GLOBE, 1.3f),
                    Key(spaceLabel, KType.SPACE, 0f), Key(returnLabel, KType.RETURN, 2.2f)
                )
            }
            else -> {
                r += c("[]{}#%^*+=")
                r += c("_\\|~<>€£¥•")
                r += listOf(Key("123", KType.MODE_NUM, 0f)) + c(".,?!'") + Key("", KType.DELETE, 0f)
                r += listOf(
                    Key("ABC", KType.MODE_ABC, 1.3f), Key("", KType.GLOBE, 1.3f),
                    Key(spaceLabel, KType.SPACE, 0f), Key(returnLabel, KType.RETURN, 2.2f)
                )
            }
        }
        rows = r
    }

    private fun layoutKeys() {
        val w = width.toFloat()
        if (w <= 0f) return
        val unit = (w - 2 * side - 9 * hGap) / 10f
        rows.forEachIndexed { ri, row ->
            val top = topPad + ri * (keyH + vGap)
            val avail = w - 2 * side - hGap * (row.size - 1)
            var fixed = 0f
            var flex = 0
            for (k in row) if (k.weight > 0f) fixed += k.weight * unit + (k.weight - 1f) * hGap else flex++
            val flexW = if (flex > 0) (avail - fixed) / flex else 0f
            var x = side
            for (k in row) {
                val kw = if (k.weight > 0f) k.weight * unit + (k.weight - 1f) * hGap else flexW
                k.rect.set(x, top, x + kw, top + keyH)
                x += kw + hGap
            }
        }
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val h = (topPad + 4 * keyH + 3 * vGap + bottomPad).toInt()
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), h)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        layoutKeys()
    }

    // ---------- Drawing ----------
    override fun onDraw(c: Canvas) {
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val bg = if (dark) 0xFF242426.toInt() else 0xFFD1D4D9.toInt()
        val letterC = if (dark) 0xFF636366.toInt() else 0xFFFFFFFF.toInt()
        val specialC = if (dark) 0xFF3A3A3C.toInt() else 0xFFACB1BA.toInt()
        val shadowC = if (dark) 0xFF0E0E0F.toInt() else 0xFF888A8E.toInt()
        val textC = if (dark) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        val blue = 0xFF007AFF.toInt()

        c.drawColor(bg)

        for (row in rows) for (k in row) {
            if (k.type == KType.SPACER) continue
            val r = k.rect
            val isLetterStyle = k.type == KType.CHAR || k.type == KType.SPACE
            val isBlueReturn = k.type == KType.RETURN && returnBlue
            val pressed = k === pressedKey

            val fill = when {
                isBlueReturn -> if (pressed) 0xFF0A5FCF.toInt() else blue
                isLetterStyle -> if (pressed) specialC else letterC
                k.type == KType.SHIFT && shift != 0 -> letterC
                else -> if (pressed) letterC else specialC
            }

            paint.style = Paint.Style.FILL
            paint.color = shadowC
            c.drawRoundRect(r.left, r.top + dp(1f), r.right, r.bottom + dp(1f), radius, radius, paint)
            paint.color = fill
            c.drawRoundRect(r, radius, radius, paint)

            val fg = if (isBlueReturn) 0xFFFFFFFF.toInt() else textC
            drawContent(c, k, fg)
        }

        val pk = pressedKey
        if (pk != null && pk.type == KType.CHAR) {
            val r = pk.rect
            val extra = dp(10f)
            var left = r.left - extra
            var right = r.right + extra
            if (left < dp(2f)) { right += dp(2f) - left; left = dp(2f) }
            if (right > width - dp(2f)) { left -= right - (width - dp(2f)); right = width - dp(2f) }
            val top = RectF(left, r.top - keyH * 0.95f, right, r.top + dp(6f))
            val path = Path()
            path.addRoundRect(top, dp(8f), dp(8f), Path.Direction.CW)
            val neck = Path()
            neck.addRoundRect(r, radius, radius, Path.Direction.CW)
            path.op(neck, Path.Op.UNION)

            paint.style = Paint.Style.FILL
            c.save()
            c.translate(0f, dp(1f))
            paint.color = shadowC
            c.drawPath(path, paint)
            c.restore()
            paint.color = letterC
            c.drawPath(path, paint)

            textPaint.color = textC
            textPaint.textSize = dp(34f)
            val cy = (top.top + r.top) / 2f
            val fm = textPaint.fontMetrics
            c.drawText(pk.label, (left + right) / 2f, cy - (fm.ascent + fm.descent) / 2f, textPaint)
        }
    }

    private fun drawContent(c: Canvas, k: Key, fg: Int) {
        val r = k.rect
        val cx = r.centerX()
        val cy = r.centerY()
        paint.color = fg
        paint.strokeWidth = dp(1.7f)
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeCap = Paint.Cap.ROUND
        textPaint.color = fg

        when (k.type) {
            KType.CHAR -> drawText(c, k.label, cx, cy, dp(24f))
            KType.SPACE, KType.MODE_NUM, KType.MODE_ABC, KType.MODE_SYM, KType.RETURN ->
                drawText(c, k.label, cx, cy, dp(16f))
            KType.SHIFT -> {
                val s = dp(9f)
                val p = Path()
                p.moveTo(cx, cy - s); p.lineTo(cx + s, cy); p.lineTo(cx + s * 0.4f, cy)
                p.lineTo(cx + s * 0.4f, cy + s * 0.9f); p.lineTo(cx - s * 0.4f, cy + s * 0.9f)
                p.lineTo(cx - s * 0.4f, cy); p.lineTo(cx - s, cy); p.close()
                paint.style = if (shift != 0) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
                c.drawPath(p, paint)
                if (shift == 2) {
                    paint.style = Paint.Style.STROKE
                    c.drawLine(cx - s * 0.4f, cy + s * 1.35f, cx + s * 0.4f, cy + s * 1.35f, paint)
                }
            }
            KType.DELETE -> {
                val s = dp(9f)
                val p = Path()
                p.moveTo(cx - s * 1.5f, cy); p.lineTo(cx - s * 0.6f, cy - s * 0.85f)
                p.lineTo(cx + s * 1.3f, cy - s * 0.85f); p.lineTo(cx + s * 1.3f, cy + s * 0.85f)
                p.lineTo(cx - s * 0.6f, cy + s * 0.85f); p.close()
                paint.style = Paint.Style.STROKE
                c.drawPath(p, paint)
                val xc = cx + s * 0.35f
                val q = s * 0.35f
                c.drawLine(xc - q, cy - q, xc + q, cy + q, paint)
                c.drawLine(xc - q, cy + q, xc + q, cy - q, paint)
            }
            KType.GLOBE -> {
                val g = dp(9f)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = dp(1.4f)
                c.drawCircle(cx, cy, g, paint)
                c.drawOval(RectF(cx - g * 0.45f, cy - g, cx + g * 0.45f, cy + g), paint)
                c.drawLine(cx - g, cy, cx + g, cy, paint)
            }
            else -> {}
        }
    }

    private fun drawText(c: Canvas, t: String, cx: Float, cy: Float, size: Float) {
        textPaint.textSize = size
        val fm = textPaint.fontMetrics
        c.drawText(t, cx, cy - (fm.ascent + fm.descent) / 2f, textPaint)
    }

    // ---------- Touch ----------
    private fun keyAt(x: Float, y: Float): Key? {
        val yy = y.coerceIn(topPad + 1f, height - bottomPad - 1f)
        for (row in rows) for (k in row) {
            if (k.type == KType.SPACER) continue
            val r = k.rect
            if (x >= r.left - hGap / 2 && x <= r.right + hGap / 2 &&
                yy >= r.top - vGap / 2 && yy <= r.bottom + vGap / 2) return k
        }
        return null
    }

    private fun press(k: Key?) {
        handler.removeCallbacks(longRunnable)
        longHandled = false
        pressedKey = k
        invalidate()
        if (k != null) {
            listener.onPress(k)
            if (k.type == KType.GLOBE) handler.postDelayed(longRunnable, 450)
            if (k.type == KType.DELETE) {
                listener.onKey(k)
                handler.postDelayed(repeat, 400)
            }
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                press(keyAt(e.x, e.y))
            }
            MotionEvent.ACTION_MOVE -> {
                val k = keyAt(e.x, e.y)
                if (k !== pressedKey) {
                    handler.removeCallbacks(repeat)
                    press(k)
                }
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(repeat)
                handler.removeCallbacks(longRunnable)
                val k = pressedKey
                pressedKey = null
                if (k != null && k.type != KType.DELETE && !longHandled) listener.onKey(k)
                longHandled = false
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(repeat)
                handler.removeCallbacks(longRunnable)
                pressedKey = null
                invalidate()
            }
        }
        return true
    }
}
