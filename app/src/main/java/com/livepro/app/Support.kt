package com.livepro.app

import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

object Cfg {
    private val defaults = mapOf(
        "title" to "🔴 EN VIVO",
        "goalName" to "Meta de likes",
        "goalMax" to "50",
        "t_back" to "⏳ Ya vuelvo…",
        "t_intro" to "👋 ¡Bienvenidos al live!",
        "t_end" to "💜 ¡Gracias por venir! Nos vemos pronto"
    )

    fun get(p: SharedPreferences, k: String): String =
        p.getString(k, null)?.takeIf { it.isNotBlank() } ?: defaults.getValue(k)
}

object Sonidos {
    private const val SR = 22050
    val nombres = listOf("🔔 Ding", "🎉 Tadá", "👏 Aplausos", "😬 Fallo", "🥁 Bombo")

    fun play(i: Int) {
        Thread {
            try {
                val data = gen(i)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SR)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(data.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(data, 0, data.size)
                track.play()
                Handler(Looper.getMainLooper()).postDelayed({
                    try { track.release() } catch (_: Exception) {}
                }, data.size * 1000L / SR + 300)
            } catch (_: Exception) {
            }
        }.start()
    }

    private fun gen(i: Int): ShortArray = when (i) {
        0 -> nota(1318.5, 0.7)
        1 -> nota(523.25, 0.12) + nota(659.25, 0.12) + nota(783.99, 0.12) + nota(1046.5, 0.7)
        2 -> aplausos()
        3 -> nota(392.0, 0.25) + nota(370.0, 0.25) + nota(349.2, 0.25) + nota(311.1, 0.8)
        else -> bombo()
    }

    private fun nota(f: Double, dur: Double): ShortArray {
        val n = (SR * dur).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / SR
            val env = exp(-4.0 * t / dur) * min(1.0, t / 0.005)
            (sin(2 * PI * f * t) * env * 0.6 * 32767).toInt().toShort()
        }
    }

    private fun aplausos(): ShortArray {
        val n = (SR * 1.6).toInt()
        val r = java.util.Random()
        return ShortArray(n) { i ->
            val t = i.toDouble() / SR
            val fade = if (t < 0.2) t / 0.2 else if (t > 1.2) (1.6 - t) / 0.4 else 1.0
            val env = fade * (0.5 + 0.5 * abs(sin(2 * PI * 14 * t)))
            ((r.nextDouble() * 2 - 1) * env * 0.5 * 32767).toInt().toShort()
        }
    }

    private fun bombo(): ShortArray {
        val n = (SR * 0.35).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / SR
            val fase = 2 * PI * (50 * t + 6 * (1 - exp(-20 * t)))
            (sin(fase) * exp(-9 * t) * 0.9 * 32767).toInt().toShort()
        }
    }
}
