package com.iosstyle.keyboard

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 3 kiểu âm thanh như iOS: phím thường, xoá, phím chức năng.
 * Muốn dùng file âm thanh riêng: bỏ key_click.wav / key_delete.wav / key_modifier.wav
 * vào app/src/main/res/raw/ -> app tự dùng thay cho âm tổng hợp.
 */
class KeySounds(private val ctx: Context) {
    companion object { const val CLICK = 0; const val DELETE = 1; const val MODIFIER = 2 }

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()
    private val ids = IntArray(3)
    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    init {
        val names = arrayOf("key_click", "key_delete", "key_modifier")
        val freqs = intArrayOf(2000, 1350, 1700)
        for (i in 0..2) {
            val res = ctx.resources.getIdentifier(names[i], "raw", ctx.packageName)
            ids[i] = if (res != 0) pool.load(ctx, res, 1)
            else pool.load(makeWav(names[i], freqs[i]).absolutePath, 1)
        }
    }

    fun play(kind: Int) {
        if (!Prefs.sound(ctx)) return
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        pool.play(ids[kind], 0.7f, 0.7f, 1, 0, 1f)
    }

    fun release() = pool.release()

    private fun makeWav(name: String, freq: Int): File {
        val rate = 44100
        val n = rate * 30 / 1000
        val rnd = java.util.Random(7)
        val bb = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray()); bb.putInt(36 + n * 2)
        bb.put("WAVE".toByteArray()); bb.put("fmt ".toByteArray())
        bb.putInt(16); bb.putShort(1); bb.putShort(1)
        bb.putInt(rate); bb.putInt(rate * 2); bb.putShort(2); bb.putShort(16)
        bb.put("data".toByteArray()); bb.putInt(n * 2)
        for (i in 0 until n) {
            val t = i.toDouble() / rate
            val tone = Math.sin(2 * Math.PI * freq * t) * Math.exp(-t * 170.0)
            val noise = (rnd.nextDouble() * 2 - 1) * Math.exp(-t * 700.0)
            val s = 0.75 * tone + 0.25 * noise
            bb.putShort((s * 0.9 * Short.MAX_VALUE).toInt().toShort())
        }
        val f = File(ctx.cacheDir, "$name.wav")
        f.writeBytes(bb.array())
        return f
    }
}
