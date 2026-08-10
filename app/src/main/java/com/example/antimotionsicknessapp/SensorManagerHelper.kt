package com.example.antimotionsicknessapp

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import kotlin.math.sqrt

class SensorManagerHelper(private val context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

    var offsetX = mutableFloatStateOf(0f)
    var offsetY = mutableFloatStateOf(0f)

    var rawGForceX = mutableFloatStateOf(0f)
    var rawGForceY = mutableFloatStateOf(0f)

    var luxLuz = mutableFloatStateOf(350f)
    var fuerzaGExcesiva = mutableStateOf(false)

    var sensibilidad = 20f

    private var filteredX = 0f
    private var filteredY = 0f
    private val alpha = 0.12f
    private var ultimoTiempoVibracion = 0L

    fun iniciar() {
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        lightSensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    fun detener() {
        try {
            sensorManager?.unregisterListener(this)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event?.let {
            if (it.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                val rawX = it.values[0]
                val rawY = it.values[1]
                val rawZ = it.values[2]

                rawGForceX.floatValue = rawX
                rawGForceY.floatValue = rawY

                // Cálculo de aceleración lineal removiendo la gravedad (~9.8 m/s^2)
                val magnitudTotal = sqrt(rawX * rawX + rawY * rawY + rawZ * rawZ)
                val deltaG = kotlin.math.abs(magnitudTotal - 9.81f)

                // Solo vibra ante sacudidas o giros bruscos (> 5.5 m/s^2 sobre la gravedad)
                if (deltaG > 5.5f) {
                    fuerzaGExcesiva.value = true
                    ejecutarVibracion()
                } else {
                    fuerzaGExcesiva.value = false
                }

                // Filtro para suavizar el movimiento visual
                filteredX += alpha * (rawX - filteredX)
                filteredY += alpha * (rawY - filteredY)

                offsetX.floatValue = -filteredX * sensibilidad
                offsetY.floatValue = filteredY * sensibilidad
            } else if (it.sensor.type == Sensor.TYPE_LIGHT) {
                luxLuz.floatValue = it.values[0]
            }
        }
    }

    private fun ejecutarVibracion() {
        val ahora = System.currentTimeMillis()
        if (ahora - ultimoTiempoVibracion > 1500) { // Máximo 1 vibración cada 1.5 segundos
            ultimoTiempoVibracion = ahora
            try {
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                vibrator?.let {
                    if (it.hasVibrator()) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            it.vibrate(VibrationEffect.createOneShot(80, VibrationEffect.DEFAULT_AMPLITUDE))
                        } else {
                            @Suppress("DEPRECATION")
                            it.vibrate(80)
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}