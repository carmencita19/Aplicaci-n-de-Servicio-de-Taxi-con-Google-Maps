package com.example.maps1

import android.location.Geocoder
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.maps1.databinding.ActivitySolicitarTaxiBinding
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.*
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.*

class SolicitarTaxiActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var binding: ActivitySolicitarTaxiBinding
    private lateinit var mMap: GoogleMap
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    // Ubicación de origen (viene desde MainActivity)
    private var origenLat: Double = 0.0
    private var origenLng: Double = 0.0
    private var origenDireccion: String = ""

    // Ubicación de destino (seleccionada por el usuario)
    private var destinoLat: Double? = null
    private var destinoLng: Double? = null
    private var destinoDireccion: String = ""

    // Marcadores
    private var markerOrigen: Marker? = null
    private var markerDestino: Marker? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivitySolicitarTaxiBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Inicializar Firebase
        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        // Obtener ubicación de origen desde Intent
        origenLat = intent.getDoubleExtra("lat", 0.0)
        origenLng = intent.getDoubleExtra("lng", 0.0)

        // Validar que se recibió la ubicación
        if (origenLat == 0.0 && origenLng == 0.0) {
            Toast.makeText(this, "Error: No se pudo obtener la ubicación", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Obtener dirección del origen
        origenDireccion = obtenerDireccion(origenLat, origenLng)
        binding.tvOrigenActual.text = "Origen: $origenDireccion"

        // Inicializar mapa
        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.mapSolicitud) as SupportMapFragment
        mapFragment.getMapAsync(this)

        setupListeners()
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap

        // Configurar estilo del mapa
        mMap.mapType = GoogleMap.MAP_TYPE_NORMAL
        mMap.uiSettings.isZoomControlsEnabled = true
        mMap.uiSettings.isCompassEnabled = true

        // Agregar marcador de origen
        val origen = LatLng(origenLat, origenLng)
        markerOrigen = mMap.addMarker(
            MarkerOptions()
                .position(origen)
                .title("Tu ubicación")
                .snippet(origenDireccion)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
        )

        // Mover cámara al origen
        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(origen, 14f))

        // Listener para seleccionar destino en el mapa
        mMap.setOnMapClickListener { latLng ->
            seleccionarDestino(latLng)
        }
    }

    private fun setupListeners() {
        // Botón confirmar solicitud
        binding.btnConfirmarSolicitud.setOnClickListener {
            if (destinoLat != null && destinoLng != null) {
                mostrarDialogoConfirmacion()
            } else {
                Toast.makeText(this, "Seleccione un destino en el mapa", Toast.LENGTH_SHORT).show()
            }
        }

        // Botón cancelar
        binding.btnCancelar.setOnClickListener {
            finish()
        }
    }

    private fun seleccionarDestino(latLng: LatLng) {
        destinoLat = latLng.latitude
        destinoLng = latLng.longitude

        // Obtener dirección del destino
        destinoDireccion = obtenerDireccion(destinoLat!!, destinoLng!!)

        // Actualizar UI
        binding.tvDestinoSeleccionado.text = "Destino: $destinoDireccion"
        binding.tvDestinoSeleccionado.setTextColor(resources.getColor(android.R.color.black))

        // Habilitar botón de confirmar
        binding.btnConfirmarSolicitud.isEnabled = true
        binding.btnConfirmarSolicitud.backgroundTintList =
            resources.getColorStateList(android.R.color.holo_green_dark)

        // Eliminar marcador anterior de destino si existe
        markerDestino?.remove()

        // Agregar nuevo marcador de destino
        markerDestino = mMap.addMarker(
            MarkerOptions()
                .position(latLng)
                .title("Destino")
                .snippet(destinoDireccion)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
        )

        // Ajustar cámara para mostrar ambos puntos
        ajustarCamara()
    }

    private fun ajustarCamara() {
        if (destinoLat != null && destinoLng != null) {
            val builder = LatLngBounds.Builder()
            builder.include(LatLng(origenLat, origenLng))
            builder.include(LatLng(destinoLat!!, destinoLng!!))

            val bounds = builder.build()
            val padding = 150 // Padding en píxeles

            mMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, padding))
        }
    }

    private fun obtenerDireccion(lat: Double, lng: Double): String {
        return try {
            val geocoder = Geocoder(this, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lng, 1)

            if (addresses != null && addresses.isNotEmpty()) {
                val address = addresses[0]
                // Intentar obtener una dirección legible
                address.getAddressLine(0) ?: "Lat: ${String.format("%.4f", lat)}, Lng: ${String.format("%.4f", lng)}"
            } else {
                "Lat: ${String.format("%.4f", lat)}, Lng: ${String.format("%.4f", lng)}"
            }
        } catch (e: Exception) {
            "Lat: ${String.format("%.4f", lat)}, Lng: ${String.format("%.4f", lng)}"
        }
    }

    private fun mostrarDialogoConfirmacion() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Confirmar Solicitud")
        builder.setMessage(
            "¿Desea solicitar un taxi?\n\n" +
                    "Origen: $origenDireccion\n\n" +
                    "Destino: $destinoDireccion"
        )

        builder.setPositiveButton("Confirmar") { dialog, _ ->
            solicitarTaxi()
            dialog.dismiss()
        }

        builder.setNegativeButton("Cancelar") { dialog, _ ->
            dialog.cancel()
        }

        builder.show()
    }

    private fun solicitarTaxi() {
        val clienteId = auth.currentUser?.uid

        if (clienteId == null) {
            Toast.makeText(this, "Error: Usuario no autenticado", Toast.LENGTH_SHORT).show()
            return
        }

        if (destinoLat == null || destinoLng == null) {
            Toast.makeText(this, "Error: Seleccione un destino", Toast.LENGTH_SHORT).show()
            return
        }

        // Mostrar loading
        binding.progressBar.visibility = View.VISIBLE
        binding.btnConfirmarSolicitud.isEnabled = false

        // Crear objeto de viaje
        val viaje = hashMapOf(
            "clienteId" to clienteId,
            "conductorId" to "",
            "origenLat" to origenLat,
            "origenLng" to origenLng,
            "destinoLat" to destinoLat!!,
            "destinoLng" to destinoLng!!,
            "origenDireccion" to origenDireccion,
            "destinoDireccion" to destinoDireccion,
            "estado" to "pendiente",
            "monto" to 0.0,
            "fecha" to Timestamp.now(),
            "pagoEstado" to "pendiente"
        )

        // Guardar en Firestore
        db.collection("viajes")
            .add(viaje)
            .addOnSuccessListener { documentReference ->
                // Ocultar loading
                binding.progressBar.visibility = View.GONE

                Toast.makeText(
                    this,
                    "¡Solicitud enviada! Esperando conductor...",
                    Toast.LENGTH_LONG
                ).show()

                // Actualizar lugares visitados
                actualizarLugarVisitado(destinoLat!!, destinoLng!!, destinoDireccion)

                // Volver a MainActivity
                finish()
            }
            .addOnFailureListener { e ->
                // Ocultar loading
                binding.progressBar.visibility = View.GONE
                binding.btnConfirmarSolicitud.isEnabled = true

                Toast.makeText(
                    this,
                    "Error al enviar solicitud: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun actualizarLugarVisitado(lat: Double, lng: Double, direccion: String) {
        val clienteId = auth.currentUser?.uid ?: return

        // Buscar si ya existe este lugar cercano (radio de ~100 metros)
        db.collection("lugares_visitados")
            .whereEqualTo("clienteId", clienteId)
            .get()
            .addOnSuccessListener { documents ->
                var lugarExistenteId: String? = null
                var visitasActuales = 0

                // Buscar lugar dentro del radio
                for (doc in documents) {
                    val lugarLat = doc.getDouble("lat") ?: 0.0
                    val lugarLng = doc.getDouble("lng") ?: 0.0

                    val distance = FloatArray(1)
                    android.location.Location.distanceBetween(
                        lat, lng,
                        lugarLat, lugarLng,
                        distance
                    )

                    // Si está dentro de 100 metros, considerarlo el mismo lugar
                    if (distance[0] < 100) {
                        lugarExistenteId = doc.id
                        visitasActuales = (doc.getLong("cantidadVisitas") ?: 0).toInt()
                        break
                    }
                }

                if (lugarExistenteId != null) {
                    // Actualizar contador de visitas
                    db.collection("lugares_visitados")
                        .document(lugarExistenteId)
                        .update("cantidadVisitas", visitasActuales + 1)
                } else {
                    // Crear nuevo lugar visitado
                    val nuevoLugar = hashMapOf(
                        "clienteId" to clienteId,
                        "lat" to lat,
                        "lng" to lng,
                        "direccion" to direccion,
                        "cantidadVisitas" to 1
                    )
                    db.collection("lugares_visitados").add(nuevoLugar)
                }
            }
    }
}