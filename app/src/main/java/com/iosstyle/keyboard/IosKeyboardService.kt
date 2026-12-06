package com.iosstyle.keyboard

import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.SystemClock
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager

class IosKeyboardService : InputMethodService(), KeyboardView.Listener {

    private lateinit var kv: KeyboardView
    private lateinit var sounds: KeySounds
    private var mode = KeyboardView.LETTERS
    private var shift = 0
    private var lastShiftTap = 0L
    private var lastSpace = 0L
    private var actionId = 0 // 0 = Enter thường

    private var vi = true          // đang ở chế độ Tiếng Việt (Telex)
    private var fieldOk = true     // ô nhập hiện tại có dùng Telex được không
    private var word = ""          // từ đang gõ dở (composing)

    override fun onCreate() {
        super.onCreate()
        sounds = KeySounds(this)
    }

    override fun onDestroy() {
        sounds.release()
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        kv = KeyboardView(this, this)
        return kv
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        word = ""
        vi = Prefs.vi(this)
        kv.setLanguage(vi)

        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        fieldOk = cls == InputType.TYPE_CLASS_TEXT && variation != InputType.TYPE_TEXT_VARIATION_PASSWORD &&
                variation != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD &&
                variation != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD &&
                variation != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS &&
                variation != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS &&
                variation != InputType.TYPE_TEXT_VARIATION_URI

        mode = if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE)
            KeyboardView.NUMBERS else KeyboardView.LETTERS
        kv.setMode(mode)

        val action = info.imeOptions and EditorInfo.IME_MASK_ACTION
        val noEnterAction = (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        val label = when {
            noEnterAction -> null
            action == EditorInfo.IME_ACTION_GO -> "go"
            action == EditorInfo.IME_ACTION_SEARCH -> "search"
            action == EditorInfo.IME_ACTION_SEND -> "send"
            action == EditorInfo.IME_ACTION_NEXT -> "next"
            action == EditorInfo.IME_ACTION_DONE -> "done"
            else -> null
        }
        actionId = if (label != null) action else 0
        kv.setReturn(label ?: "return", label != null)

        shift = 0
        kv.setShift(0)
        autoShift()
    }

    override fun onFinishInput() {
        word = ""
        super.onFinishInput()
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        // Người dùng chạm sang chỗ khác -> bỏ từ đang gõ dở
        if (word.isNotEmpty() && (newSelStart != candidatesEnd || newSelEnd != candidatesEnd)) {
            word = ""
            currentInputConnection?.finishComposingText()
        }
    }

    private fun finishWord() {
        if (word.isNotEmpty()) {
            word = ""
            currentInputConnection?.finishComposingText()
        }
    }

    // ---------- Listener ----------
    override fun onPress(key: Key) {
        val kind = when (key.type) {
            KType.DELETE -> KeySounds.DELETE
            KType.SHIFT, KType.MODE_NUM, KType.MODE_ABC, KType.MODE_SYM, KType.GLOBE -> KeySounds.MODIFIER
            else -> KeySounds.CLICK
        }
        sounds.play(kind)
        if (Prefs.haptic(this)) kv.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    override fun onLongPress(key: Key) {
        if (key.type == KType.GLOBE) {
            finishWord()
            switchKeyboard()
        }
    }

    override fun onKey(key: Key) {
        val ic = currentInputConnection ?: return
        when (key.type) {
            KType.CHAR -> {
                val ch = key.label[0]
                if (vi && fieldOk && mode == KeyboardView.LETTERS && key.label.length == 1 && ch.isLetter()) {
                    word = Telex.type(word, ch)
                    ic.setComposingText(word, 1)
                } else {
                    finishWord()
                    ic.commitText(key.label, 1)
                }
                lastSpace = 0
                if (shift == 1) { shift = 0; kv.setShift(0) }
                autoShift()
            }
            KType.SPACE -> {
                finishWord()
                val now = SystemClock.uptimeMillis()
                if (now - lastSpace < 400) {
                    val before = ic.getTextBeforeCursor(2, 0)
                    if (before != null && before.length == 2 && before[1] == ' ' && before[0].isLetterOrDigit()) {
                        ic.deleteSurroundingText(1, 0)
                        ic.commitText(". ", 1)
                        lastSpace = 0
                        autoShift()
                        return
                    }
                }
                ic.commitText(" ", 1)
                lastSpace = now
                autoShift()
            }
            KType.DELETE -> {
                if (word.isNotEmpty()) {
                    word = word.dropLast(1)
                    if (word.isEmpty()) ic.commitText("", 1) else ic.setComposingText(word, 1)
                } else {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
                }
                autoShift()
            }
            KType.RETURN -> {
                finishWord()
                if (actionId != 0) ic.performEditorAction(actionId)
                else sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
                lastSpace = 0
                autoShift()
            }
            KType.SHIFT -> {
                val now = SystemClock.uptimeMillis()
                shift = if (now - lastShiftTap < 350) 2 else if (shift == 0) 1 else 0
                lastShiftTap = now
                kv.setShift(shift)
            }
            KType.MODE_NUM -> { finishWord(); mode = KeyboardView.NUMBERS; kv.setMode(mode) }
            KType.MODE_SYM -> { finishWord(); mode = KeyboardView.SYMBOLS; kv.setMode(mode) }
            KType.MODE_ABC -> { finishWord(); mode = KeyboardView.LETTERS; kv.setMode(mode); autoShift() }
            KType.GLOBE -> {
                // Chạm: đổi Tiếng Việt <-> English. Giữ lâu: đổi bàn phím khác của hệ thống.
                finishWord()
                vi = !vi
                Prefs.setVi(this, vi)
                kv.setLanguage(vi)
            }
            else -> {}
        }
    }

    private fun autoShift() {
        if (mode != KeyboardView.LETTERS || shift == 2) return
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo ?: return
        val caps = ic.getCursorCapsMode(info.inputType)
        val s = if (caps != 0) 1 else 0
        if (s != shift) { shift = s; kv.setShift(s) }
    }

    private fun switchKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        if (Build.VERSION.SDK_INT >= 28) {
            if (!switchToNextInputMethod(false)) imm.showInputMethodPicker()
        } else {
            imm.showInputMethodPicker()
        }
    }
}
