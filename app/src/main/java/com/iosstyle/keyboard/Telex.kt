package com.iosstyle.keyboard

/** Bộ gõ Telex: nhận từ đang gõ + phím mới, trả về từ mới. */
object Telex {
    // Mỗi hàng: không dấu, huyền, sắc, hỏi, ngã, nặng
    private val ROWS = arrayOf(
        "aàáảãạ", "ăằắẳẵặ", "âầấẩẫậ", "eèéẻẽẹ", "êềếểễệ", "iìíỉĩị",
        "oòóỏõọ", "ôồốổỗộ", "ơờớởỡợ", "uùúủũụ", "ưừứửữự", "yỳýỷỹỵ"
    )
    private val MARKED = setOf(1, 2, 4, 7, 8, 10)
    private val rowMap = HashMap<Char, Int>()
    private val toneMap = HashMap<Char, Int>()

    init {
        for (r in ROWS.indices) for (t in 0 until 6) {
            val ch = ROWS[r][t]
            rowMap[ch] = r
            toneMap[ch] = t
        }
    }

    private fun row(c: Char): Int = rowMap[c.lowercaseChar()] ?: -1
    private fun tone(c: Char): Int = toneMap[c.lowercaseChar()] ?: 0
    private fun isVowel(c: Char): Boolean = rowMap.containsKey(c.lowercaseChar())
    private fun make(r: Int, t: Int, up: Boolean): Char {
        val ch = ROWS[r][t]
        return if (up) ch.uppercaseChar() else ch
    }

    private fun setRowTone(w: String, i: Int, r: Int = -1, t: Int = -1): String {
        val c = w[i]
        val rr = if (r < 0) row(c) else r
        val tt = if (t < 0) tone(c) else t
        return w.substring(0, i) + make(rr, tt, c.isUpperCase()) + w.substring(i + 1)
    }

    private fun stripTones(w: String): String {
        val sb = StringBuilder()
        for (c in w) sb.append(if (isVowel(c)) make(row(c), 0, c.isUpperCase()) else c)
        return sb.toString()
    }

    private fun currentTone(w: String): Int {
        for (c in w) if (isVowel(c) && tone(c) != 0) return tone(c)
        return 0
    }

    /** Cụm nguyên âm của âm tiết: [bắt đầu, kết thúc] hoặc null. */
    private fun nucleus(w: String): IntArray? {
        var s = -1
        for (i in w.indices) if (isVowel(w[i])) { s = i; break }
        if (s < 0) return null
        if (s > 0 && w[s - 1].lowercaseChar() == 'q' && row(w[s]) == 9 &&
            s + 1 < w.length && isVowel(w[s + 1])) s++
        if (s > 0 && w[s - 1].lowercaseChar() == 'g' && row(w[s]) == 5 &&
            s + 1 < w.length && isVowel(w[s + 1])) s++
        var e = s
        while (e < w.length && isVowel(w[e])) e++
        return intArrayOf(s, e - 1)
    }

    /** Vị trí nguyên âm sẽ đặt dấu thanh (kiểu mới: hoà, khoẻ, thuý). */
    private fun toneIndex(w: String): Int {
        val n = nucleus(w) ?: return -1
        val a = n[0]
        val b = n[1]
        val len = b - a + 1
        var m = -1
        for (i in a..b) if (row(w[i]) in MARKED) m = i
        if (m >= 0) return m
        if (len == 1) return a
        if (len == 2) {
            if (b + 1 < w.length) return b
            val pair = ROWS[row(w[a])][0].toString() + ROWS[row(w[b])][0]
            return if (pair == "oa" || pair == "oe" || pair == "uy") b else a
        }
        return a + 1
    }

    /** "ưo" không tồn tại trong tiếng Việt -> "ươ". */
    private fun normalize(w: String): String {
        var s = w
        for (i in 0 until s.length - 1) {
            if (row(s[i]) == 10 && row(s[i + 1]) == 6) s = setRowTone(s, i + 1, r = 8)
        }
        return s
    }

    fun type(w: String, key: Char): String {
        val r = typeRaw(w, key)
        return if ("aeiouyw".indexOf(key.lowercaseChar()) >= 0) r else normalize(r)
    }

    private fun typeRaw(w: String, key: Char): String {
        val k = key.lowercaseChar()
        when (k) {
            's', 'f', 'r', 'x', 'j', 'z' -> {
                if (w.none { isVowel(it) }) return w + key
                val cur = currentTone(w)
                val nt = when (k) { 'f' -> 1; 's' -> 2; 'r' -> 3; 'x' -> 4; 'j' -> 5; else -> 0 }
                if (k == 'z') {
                    if (cur == 0) return w + key
                } else if (cur == nt) {
                    return stripTones(w) + key
                }
                val base = stripTones(w)
                val idx = toneIndex(base)
                if (idx < 0) return w + key
                return setRowTone(base, idx, t = nt)
            }
            'a', 'e', 'o' -> {
                val plain = when (k) { 'a' -> 0; 'e' -> 3; else -> 6 }
                val circ = when (k) { 'a' -> 2; 'e' -> 4; else -> 7 }
                for (i in w.length - 1 downTo 0) {
                    val r = row(w[i])
                    if (r == plain) return setRowTone(w, i, r = circ)
                    if (r == circ) return setRowTone(w, i, r = plain) + key
                }
                return w + key
            }
            'd' -> {
                if (w.length == 1 && w[0].lowercaseChar() == 'd') return if (w[0] == 'D') "Đ" else "đ"
                if (w.length == 1 && w[0].lowercaseChar() == 'đ') return (if (w[0] == 'Đ') "D" else "d") + key
                return w + key
            }
            'w' -> {
                val n = nucleus(w)
                if (n == null) return w + (if (key == 'W') 'Ư' else 'ư')
                val a = n[0]
                val b = n[1]
                for (i in a until b) {
                    val r1 = row(w[i])
                    val r2 = row(w[i + 1])
                    if ((r1 == 9 || r1 == 10) && (r2 == 6 || r2 == 8) && !(r1 == 10 && r2 == 8)) {
                        return setRowTone(setRowTone(w, i, r = 10), i + 1, r = 8)
                    }
                    if (r1 == 10 && r2 == 8) {
                        return setRowTone(setRowTone(w, i, r = 9), i + 1, r = 6) + key
                    }
                }
                if (b - a == 1 && row(w[a]) == 9 && row(w[b]) == 0 &&
                    !(a > 0 && w[a - 1].lowercaseChar() == 'q')) {
                    return setRowTone(w, a, r = 10)
                }
                for (i in b downTo a) {
                    when (row(w[i])) {
                        0 -> return setRowTone(w, i, r = 1)
                        6 -> return setRowTone(w, i, r = 8)
                        9 -> return setRowTone(w, i, r = 10)
                        1 -> return setRowTone(w, i, r = 0) + key
                        8 -> return setRowTone(w, i, r = 6) + key
                        10 -> return setRowTone(w, i, r = 9) + key
                    }
                }
                return w + key
            }
        }
        return w + key
    }
}
