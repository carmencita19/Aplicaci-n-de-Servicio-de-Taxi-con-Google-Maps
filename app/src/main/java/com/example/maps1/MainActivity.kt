package com.example.maps1

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import com.example.maps1.databinding.ActivityMainBinding
import com.example.maps1.models.LugarVisitado
import com.example.maps1.models.User
import com.google.android.gms.location.*
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var mMap: GoogleMap
    private lateinit var binding: ActivityMainBinding

    private lateinit var fusedLocationProviderClient: FusedLocationProviderClient
    private lateinit var locationRequest: LocationRequest
    private lateinit var locationCallback: LocationCallback
    private var currentMarker: Marker? = null
    private var currentLocation: Location? = null

    // Firebase
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var currentUser: User? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Inicializar Firebase
        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        // Verificar si el usuario NO está autenticado
        if (auth.currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }



        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // BOTÓN DE CERRAR SESIÓN
        binding.btnCerrarSesion.setOnClickListener {
            FirebaseAuth.getInstance().signOut()

            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
        }

        // Inicializar mapa
        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        // Configurar ubicación
        fusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(this)

        locationRequest = LocationRequest.create().apply {
            interval = 10000
            fastestInterval = 5000
            priority = LocationRequest.PRIORITY_HIGH_ACCURACY
        }

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                for (location in locationResult.locations) {
                    updateLocation(location)
                    currentLocation = location
                }
            }

        }

        // Cargar datos del usuario y configurar UI
        loadUserData()
        setupButtons()
    }

    private fun loadUserData() {
        val userId = auth.currentUser?.uid ?: return

        db.collection("users").document(userId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    currentUser = document.toObject(User::class.java)
                    setupUIForUserRole()
                } else {
                    Toast.makeText(
                        this,
                        "Usuario no encontrado en la base de datos",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    this,
                    "Error al cargar usuario: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private fun setupUIForUserRole() {
        currentUser?.let { user ->
            when (user.rol) {
                "CLIENTE" -> {
                    // Mostrar botones de cliente
                    binding.btnSolicitarTaxi.visibility = View.VISIBLE
                    binding.btnHistorialViajes.visibility = View.VISIBLE

                    // Ocultar botones de conductor
                    binding.btnSolicitudesPendientes.visibility = View.GONE
                    binding.btnHistorialGanancias.visibility = View.GONE
                }
                "CONDUCTOR" -> {
                    // Ocultar botones de cliente
                    binding.btnSolicitarTaxi.visibility = View.GONE
                    binding.btnHistorialViajes.visibility = View.GONE

                    // Mostrar botones de conductor
                    binding.btnSolicitudesPendientes.visibility = View.VISIBLE
                    binding.btnHistorialGanancias.visibility = View.VISIBLE
                }
                else -> {
                    Toast.makeText(
                        this,
                        "Rol de usuario no reconocido: ${user.rol}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun setupButtons() {
        // ========== BOTONES PARA CLIENTES ==========

        binding.btnSolicitarTaxi.setOnClickListener {
            if (currentLocation != null) {
                val intent = Intent(this, SolicitarTaxiActivity::class.java)
                intent.putExtra("lat", currentLocation!!.latitude)
                intent.putExtra("lng", currentLocation!!.longitude)
                startActivity(intent)
            } else {
                Toast.makeText(
                    this,
                    "Esperando ubicación actual...",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        binding.btnHistorialViajes.setOnClickListener {
            startActivity(Intent(this, HistorialViajesActivity::class.java))
        }

        // ========== BOTONES PARA CONDUCTORES ==========

        binding.btnSolicitudesPendientes.setOnClickListener {
            startActivity(Intent(this, SolicitudesPendientesActivity::class.java))
        }

        binding.btnHistorialGanancias.setOnClickListener {
            startActivity(Intent(this, HistorialGananciasActivity::class.java))
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap

        if (checkLocationPermission()) {
            enableMyLocation()
        }
    }

    private fun checkLocationPermission(): Boolean {
        return if (
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissionsLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            false
        } else {
            true
        }
    }

    private fun enableMyLocation() {
        if (
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            mMap.isMyLocationEnabled = true
            fusedLocationProviderClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                null
            )

            // Si es cliente, cargar lugares más visitados
            currentUser?.let { user ->
                if (user.rol == "CLIENTE") {
                    cargarLugaresVisitados(user.id)
                }
            }
        }
    }

    private fun updateLocation(location: Location) {
        val latLng = LatLng(location.latitude, location.longitude)
        currentMarker?.remove()

        currentMarker = mMap.addMarker(
            MarkerOptions()
                .position(latLng)
                .title("Mi ubicación actual")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
        )

        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f))
    }

    private fun cargarLugaresVisitados(clienteId: String) {
        db.collection("lugares_visitados")
            .whereEqualTo("clienteId", clienteId)
            .orderBy("cantidadVisitas", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(5)
            .get()
            .addOnSuccessListener { documents ->
                for (document in documents) {
                    val lugar = document.toObject(LugarVisitado::class.java)
                    val latLng = LatLng(lugar.lat, lugar.lng)
                    mMap.addMarker(
                        MarkerOptions()
                            .position(latLng)
                            .title("Lugar visitado")
                            .snippet("${lugar.cantidadVisitas} veces - ${lugar.direccion}")
                            .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
                    )
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    this,
                    "Error al cargar lugares: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            enableMyLocation()
        } else {
            Toast.makeText(
                this,
                "Permisos de ubicación no concedidos",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Detener actualizaciones de ubicación
        fusedLocationProviderClient.removeLocationUpdates(locationCallback)
    }

}