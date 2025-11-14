package com.example.maps1.models

data class LugarVisitado(
    val id: String = "",
    val clienteId: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val direccion: String = "",
    val cantidadVisitas: Int = 0
)