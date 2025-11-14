package com.example.maps1.models

import com.google.firebase.Timestamp

data class Viaje(
    val id: String = "",
    val clienteId: String = "",
    val conductorId: String = "",
    val origenLat: Double = 0.0,
    val origenLng: Double = 0.0,
    val destinoLat: Double = 0.0,
    val destinoLng: Double = 0.0,
    val origenDireccion: String = "",
    val destinoDireccion: String = "",
    val estado: String = "", // "pendiente", "aceptado", "en_curso", "completado", "rechazado"
    val monto: Double = 0.0,
    val fecha: Timestamp? = null,
    val pagoEstado: String = "" // "pendiente", "pagado"
)