package com.example.antimotionsicknessapp

import android.content.Context
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.AudioManager
import kotlin.concurrent.thread

class AudioRelajanteManager(private val context: Context) {

    private var audioTrack: AudioTrack? = null
    private var isPlaying = false

    fun reproducirRuidoBlanco() {
        if (isPlaying) return
        isPlaying = true

        thread {
            val sampleRate = 44100
            val bufferSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            audioTrack = AudioTrack(
                AudioManager.STREAM_MUSIC,
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize,
                AudioTrack.MODE_STREAM
            )

            val buffer = ShortArray(bufferSize)
            audioTrack?.play()

            while (isPlaying) {
                for (i in buffer.indices) {
                    // Generación suave de ruido rosado/blanco filtrado
                    buffer[i] = ((Math.random() * 2 - 1) * 32767 * 0.15).toInt().toShort()
                }
                audioTrack?.write(buffer, 0, buffer.size)
            }
        }
    }

    fun detenerAudio() {
        isPlaying = false
        audioTrack?.stop()
        audioTrack?.release()
        audioTrack = null
    }

    fun estaReproduciendo(): Boolean = isPlaying
}