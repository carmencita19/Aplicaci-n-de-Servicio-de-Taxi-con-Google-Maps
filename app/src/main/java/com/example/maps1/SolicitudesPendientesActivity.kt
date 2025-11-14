package com.example.maps1

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.maps1.databinding.ActivitySolicitudesPendientesBinding
import com.example.maps1.models.Viaje
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

class SolicitudesPendientesActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySolicitudesPendientesBinding
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var adapter: SolicitudesAdapter
    private val solicitudes = mutableListOf<Viaje>()
    private var listenerRegistration: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivitySolicitudesPendientesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Inicializar Firebase
        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        setupRecyclerView()
        escucharSolicitudes()
    }

    private fun setupRecyclerView() {
        adapter = SolicitudesAdapter(solicitudes)
        binding.recyclerSolicitudes.layoutManager = LinearLayoutManager(this)
        binding.recyclerSolicitudes.adapter = adapter
    }

    private fun escucharSolicitudes() {
        // Mostrar loading inicial
        binding.progressBar.visibility = View.VISIBLE
        binding.recyclerSolicitudes.visibility = View.GONE
        binding.llNoSolicitudes.visibility = View.GONE

        // Escuchar en TIEMPO REAL las solicitudes pendientes
        listenerRegistration = db.collection("viajes")
            .whereEqualTo("estado", "pendiente")
            .addSnapshotListener { snapshots, e ->
                // Ocultar loading
                binding.progressBar.visibility = View.GONE

                if (e != null) {
                    Toast.makeText(
                        this,
                        "Error al cargar solicitudes: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                    binding.llNoSolicitudes.visibility = View.VISIBLE
                    return@addSnapshotListener
                }

                solicitudes.clear()

                if (snapshots != null) {
                    for (document in snapshots) {
                        val viaje = document.toObject(Viaje::class.java).copy(id = document.id)
                        solicitudes.add(viaje)
                    }
                }

                // Actualizar UI
                if (solicitudes.isEmpty()) {
                    binding.llNoSolicitudes.visibility = View.VISIBLE
                    binding.recyclerSolicitudes.visibility = View.GONE
                    binding.tvTotalSolicitudes.text = "0 solicitudes disponibles"
                } else {
                    binding.recyclerSolicitudes.visibility = View.VISIBLE
                    binding.llNoSolicitudes.visibility = View.GONE
                    binding.tvTotalSolicitudes.text = "${solicitudes.size} solicitudes disponibles"
                    adapter.notifyDataSetChanged()
                }
            }
    }

    // Adapter del RecyclerView
    inner class SolicitudesAdapter(private val solicitudes: List<Viaje>) :
        RecyclerView.Adapter<SolicitudesAdapter.SolicitudViewHolder>() {

        inner class SolicitudViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvOrigenSolicitud: TextView = view.findViewById(R.id.tvOrigenSolicitud)
            val tvDestinoSolicitud: TextView = view.findViewById(R.id.tvDestinoSolicitud)
            val tvFechaSolicitud: TextView = view.findViewById(R.id.tvFechaSolicitud)
            val btnAceptar: Button = view.findViewById(R.id.btnAceptar)
            val btnRechazar: Button = view.findViewById(R.id.btnRechazar)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SolicitudViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_solicitud, parent, false)
            return SolicitudViewHolder(view)
        }

        override fun onBindViewHolder(holder: SolicitudViewHolder, position: Int) {
            val viaje = solicitudes[position]

            // Origen
            holder.tvOrigenSolicitud.text = viaje.origenDireccion.ifEmpty {
                "Lat: ${String.format("%.4f", viaje.origenLat)}, Lng: ${String.format("%.4f", viaje.origenLng)}"
            }

            // Destino
            holder.tvDestinoSolicitud.text = viaje.destinoDireccion.ifEmpty {
                "Lat: ${String.format("%.4f", viaje.destinoLat)}, Lng: ${String.format("%.4f", viaje.destinoLng)}"
            }

            // Fecha (mostrar "hace X minutos")
            holder.tvFechaSolicitud.text = viaje.fecha?.toDate()?.let { fecha ->
                val ahora = Date()
                val diferencia = ahora.time - fecha.time
                val minutos = TimeUnit.MILLISECONDS.toMinutes(diferencia)

                when {
                    minutos < 1 -> "Hace unos segundos"
                    minutos < 60 -> "Hace $minutos min"
                    else -> {
                        val horas = TimeUnit.MILLISECONDS.toHours(diferencia)
                        "Hace $horas hr"
                    }
                }
            } ?: "Justo ahora"

            // Botón Aceptar
            holder.btnAceptar.setOnClickListener {
                mostrarDialogoMonto(viaje)
            }

            // Botón Rechazar
            holder.btnRechazar.setOnClickListener {
                mostrarDialogoRechazo(viaje)
            }
        }

        override fun getItemCount() = solicitudes.size
    }

    private fun mostrarDialogoMonto(viaje: Viaje) {
        val builder = AlertDialog.Builder(this)

        // Crear un EditText para ingresar el monto
        val input = EditText(this)
        input.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        input.hint = "Ejemplo: 15.50"
        input.setPadding(50, 30, 50, 30)

        builder.setTitle("💰 Aceptar Solicitud")
        builder.setMessage(
            "Ingrese el monto a cobrar por este viaje:\n\n" +
                    "De: ${viaje.origenDireccion}\n" +
                    "A: ${viaje.destinoDireccion}"
        )
        builder.setView(input)

        builder.setPositiveButton("✓ Aceptar y Cobrar") { dialog, _ ->
            val montoText = input.text.toString().trim()
            val monto = montoText.toDoubleOrNull()

            if (monto != null && monto > 0) {
                aceptarSolicitud(viaje.id, monto)
            } else {
                Toast.makeText(
                    this,
                    "Por favor ingrese un monto válido",
                    Toast.LENGTH_SHORT
                ).show()
            }
            dialog.dismiss()
        }

        builder.setNegativeButton("Cancelar") { dialog, _ ->
            dialog.cancel()
        }

        builder.show()
    }

    private fun mostrarDialogoRechazo(viaje: Viaje) {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("❌ Rechazar Solicitud")
        builder.setMessage(
            "¿Está seguro que desea rechazar esta solicitud?\n\n" +
                    "De: ${viaje.origenDireccion}\n" +
                    "A: ${viaje.destinoDireccion}"
        )

        builder.setPositiveButton("Sí, Rechazar") { dialog, _ ->
            rechazarSolicitud(viaje.id)
            dialog.dismiss()
        }

        builder.setNegativeButton("Cancelar") { dialog, _ ->
            dialog.cancel()
        }

        builder.show()
    }

    private fun aceptarSolicitud(viajeId: String, monto: Double) {
        val conductorId = auth.currentUser?.uid

        if (conductorId == null) {
            Toast.makeText(this, "Error: No autenticado", Toast.LENGTH_SHORT).show()
            return
        }

        // Actualizar el viaje en Firestore
        db.collection("viajes").document(viajeId)
            .update(
                mapOf(
                    "conductorId" to conductorId,
                    "estado" to "aceptado",
                    "monto" to monto
                )
            )
            .addOnSuccessListener {
                Toast.makeText(
                    this,
                    "✓ Solicitud aceptada. Monto: S/. ${String.format("%.2f", monto)}",
                    Toast.LENGTH_LONG
                ).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    this,
                    "Error al aceptar: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private fun rechazarSolicitud(viajeId: String) {
        db.collection("viajes").document(viajeId)
            .update("estado", "rechazado")
            .addOnSuccessListener {
                Toast.makeText(
                    this,
                    "Solicitud rechazada",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    this,
                    "Error al rechazar: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Importante: Detener el listener cuando se cierra la actividad
        listenerRegistration?.remove()
    }
}