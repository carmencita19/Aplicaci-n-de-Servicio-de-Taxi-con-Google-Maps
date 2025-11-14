package com.example.maps1.models

data class SolicitudPago(
    val id: String = "",
    val conductor: String = "",
    val monto: Double = 0.0,
    val estado: String = "pendiente"
)
