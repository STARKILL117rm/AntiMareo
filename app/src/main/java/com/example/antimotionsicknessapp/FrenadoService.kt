package com.example.antimotionsicknessapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat

class FrenadoService : Service(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var acelerometro: Sensor? = null
    private var vibrator: Vibrator? = null
    private lateinit var emergenciaManager: EmergenciaManager

    private val CHANNEL_ID_PERSISTENTE = "canal_servicio_antimareo"
    private val CHANNEL_ID_ALERTA = "canal_alerta_frenado"
    private val NOTIFICATION_SERVICE_ID = 1001
    private val NOTIFICATION_ALERTA_ID = 2002

    private var ultimoTiempoAlerta: Long = 0

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        acelerometro = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        emergenciaManager = EmergenciaManager(this)

        crearCanalesNotificacion()
        iniciarNotificacionBarra()

        acelerometro?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun iniciarNotificacionBarra() {
        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        // Intent para disparar SOS directamente desde la barra de notificaciones
        val sosIntent = Intent(this, FrenadoService::class.java).apply {
            action = "ACCION_SOS_DIRECTO"
        }
        val sosPendingIntent = PendingIntent.getService(
            this, 1, sosIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID_PERSISTENTE)
            .setContentTitle("Monitoreo AntiMareo Activo")
            .setContentText("Protección de curvas, frenados y auxilio activo en segundo plano.")
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_call, "ENVIAR AUXILIO SOS", sosPendingIntent)
            .build()

        startForeground(NOTIFICATION_SERVICE_ID, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "ACCION_SOS_DIRECTO") {
            val prefs = getSharedPreferences("AntiMareoPrefs", Context.MODE_PRIVATE)
            val numeroGuardado = prefs.getString("numero_sos", "") ?: ""
            if (numeroGuardado.isNotBlank()) {
                emergenciaManager.enviarAlertaSOS(numeroGuardado)
            }
        }
        return START_STICKY
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ACCELEROMETER) {
            val gY = event.values[1]

            if (kotlin.math.abs(gY) > 6.5f) {
                val tiempoActual = System.currentTimeMillis()
                if (tiempoActual - ultimoTiempoAlerta > 5000) {
                    ultimoTiempoAlerta = tiempoActual
                    ejecutarFeedbackHaptico()
                    enviarNotificacionAlerta()
                }
            }
        }
    }

    private fun ejecutarFeedbackHaptico() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(200)
        }
    }

    private fun enviarNotificacionAlerta() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val sosIntent = Intent(this, FrenadoService::class.java).apply {
            action = "ACCION_SOS_DIRECTO"
        }
        val sosPendingIntent = PendingIntent.getService(
            this, 2, sosIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val alertaNotification = NotificationCompat.Builder(this, CHANNEL_ID_ALERTA)
            .setContentTitle("⚠️ ¡Frenado brusco detectado!")
            .setContentText("¿Te encuentras bien o necesitas auxilio?")
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_call, "PEDIR AUXILIO AHORA", sosPendingIntent)
            .setAutoCancel(true)
            .build()

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ALERTA_ID, alertaNotification)
    }

    private fun crearCanalesNotificacion() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)

            val canalServicio = NotificationChannel(
                CHANNEL_ID_PERSISTENTE,
                "Servicio de Monitoreo",
                NotificationManager.IMPORTANCE_LOW
            )

            val canalAlerta = NotificationChannel(
                CHANNEL_ID_ALERTA,
                "Alertas de Frenado Brusco",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificaciones de alerta cuando se detecta un frenado o movimiento peligroso."
            }

            manager.createNotificationChannel(canalServicio)
            manager.createNotificationChannel(canalAlerta)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        sensorManager.unregisterListener(this)
    }
}