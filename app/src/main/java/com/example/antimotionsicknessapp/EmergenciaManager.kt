package com.example.antimotionsicknessapp

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.telephony.SmsManager
import com.google.android.gms.location.LocationServices

class EmergenciaManager(private val context: Context) {

    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    fun enviarAlertaSOS(numeroTelefono: String) {
        if (numeroTelefono.isBlank()) return

        fusedLocationClient.lastLocation.addOnSuccessListener { location: Location? ->
            val mensaje = if (location != null) {
                "¡ALERTA SOS! Se ha detectado un impacto o frenado critico. Ubicacion: https://maps.google.com/?q=${location.latitude},${location.longitude}"
            } else {
                "¡ALERTA SOS! Se ha detectado un impacto o frenado critico. No se pudo obtener la ubicacion exacta."
            }

            try {
                val smsManager = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    context.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                smsManager?.sendTextMessage(numeroTelefono, null, mensaje, null, null)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}