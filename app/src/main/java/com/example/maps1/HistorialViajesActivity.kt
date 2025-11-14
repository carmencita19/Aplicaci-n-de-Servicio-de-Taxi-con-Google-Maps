package com.example.maps1

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.maps1.databinding.ActivityHistorialViajesBinding
import com.example.maps1.models.Viaje
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.*

class HistorialViajesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHistorialViajesBinding
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var adapter: ViajesAdapter
    private val viajes = mutableListOf<Viaje>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHistorialViajesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Inicializar Firebase
        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        setupRecyclerView()
        cargarHistorial()
    }

    private fun setupRecyclerView() {
        adapter = ViajesAdapter(viajes)
        binding.recyclerViajes.layoutManager = LinearLayoutManager(this)
        binding.recyclerViajes.adapter = adapter
    }

    private fun cargarHistorial() {
        val clienteId = auth.currentUser?.uid

        if (clienteId == null) {
            Toast.makeText(this, "Error: Usuario no autenticado", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        binding.progressBar.visibility = View.VISIBLE
        binding.recyclerViajes.visibility = View.GONE
        binding.llNoViajes.visibility = View.GONE

        db.collection("viajes")
            .whereEqualTo("clienteId", clienteId)
            .orderBy("fecha", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { documents ->
                binding.progressBar.visibility = View.GONE
                viajes.clear()

                for (document in documents) {
                    val viaje = document.toObject(Viaje::class.java).copy(id = document.id)
                    viajes.add(viaje)
                }

                if (viajes.isEmpty()) {
                    binding.llNoViajes.visibility = View.VISIBLE
                    binding.recyclerViajes.visibility = View.GONE
                    binding.tvTotalViajes.text = "Total: 0 viajes"
                } else {
                    binding.recyclerViajes.visibility = View.VISIBLE
                    binding.llNoViajes.visibility = View.GONE
                    binding.tvTotalViajes.text = "Total: ${viajes.size} viajes"
                    adapter.notifyDataSetChanged()
                }
            }
            .addOnFailureListener { e ->
                binding.progressBar.visibility = View.GONE
                binding.llNoViajes.visibility = View.VISIBLE
                Toast.makeText(this, "Error al cargar historial: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // Adapter del RecyclerView
    inner class ViajesAdapter(private val viajes: List<Viaje>) :
        RecyclerView.Adapter<ViajesAdapter.ViajeViewHolder>() {

        inner class ViajeViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvOrigen: TextView = view.findViewById(R.id.tvOrigen)
            val tvDestino: TextView = view.findViewById(R.id.tvDestino)
            val tvFecha: TextView = view.findViewById(R.id.tvFecha)
            val tvEstado: TextView = view.findViewById(R.id.tvEstado)
            val tvMonto: TextView = view.findViewById(R.id.tvMonto)
            val tvPagoEstado: TextView = view.findViewById(R.id.tvPagoEstado)
            val btnPagar: Button = view.findViewById(R.id.btnPagar)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViajeViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_viaje, parent, false)
            return ViajeViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViajeViewHolder, position: Int) {
            val viaje = viajes[position]

            // Origen
            holder.tvOrigen.text = viaje.origenDireccion.ifEmpty {
                "Lat: ${String.format("%.4f", viaje.origenLat)}, Lng: ${String.format("%.4f", viaje.origenLng)}"
            }

            // Destino
            holder.tvDestino.text = viaje.destinoDireccion.ifEmpty {
                "Lat: ${String.format("%.4f", viaje.destinoLat)}, Lng: ${String.format("%.4f", viaje.destinoLng)}"
            }

            // Fecha
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            holder.tvFecha.text = viaje.fecha?.toDate()?.let { sdf.format(it) } ?: "Fecha no disponible"

            // Estado
            holder.tvEstado.text = viaje.estado.uppercase()
            when (viaje.estado.lowercase()) {
                "pendiente" -> { holder.tvEstado.setBackgroundColor(Color.parseColor("#FF9800")); holder.tvEstado.setTextColor(Color.WHITE) }
                "aceptado" -> { holder.tvEstado.setBackgroundColor(Color.parseColor("#2196F3")); holder.tvEstado.setTextColor(Color.WHITE) }
                "en_curso" -> { holder.tvEstado.setBackgroundColor(Color.parseColor("#9C27B0")); holder.tvEstado.setTextColor(Color.WHITE) }
                "completado" -> { holder.tvEstado.setBackgroundColor(Color.parseColor("#4CAF50")); holder.tvEstado.setTextColor(Color.WHITE) }
                "rechazado" -> { holder.tvEstado.setBackgroundColor(Color.parseColor("#F44336")); holder.tvEstado.setTextColor(Color.WHITE) }
                else -> { holder.tvEstado.setBackgroundColor(Color.parseColor("#757575")); holder.tvEstado.setTextColor(Color.WHITE) }
            }

            // Monto
            if (viaje.monto > 0) {
                holder.tvMonto.text = "S/. ${String.format("%.2f", viaje.monto)}"
                holder.tvMonto.setTextColor(Color.parseColor("#4CAF50"))
            } else {
                holder.tvMonto.text = "S/. --"
                holder.tvMonto.setTextColor(Color.parseColor("#757575"))
            }

            // Estado de pago
            when (viaje.pagoEstado.lowercase()) {
                "pendiente" -> {
                    holder.tvPagoEstado.text = "• Pago pendiente"
                    holder.tvPagoEstado.setTextColor(Color.parseColor("#FF9800"))
                }
                "pagado" -> {
                    holder.tvPagoEstado.text = "• Pagado"
                    holder.tvPagoEstado.setTextColor(Color.parseColor("#4CAF50"))
                }
                else -> {
                    holder.tvPagoEstado.text = "• Sin definir"
                    holder.tvPagoEstado.setTextColor(Color.parseColor("#757575"))
                }
            }

            // BOTÓN PAGAR
            if (viaje.pagoEstado.lowercase() == "pendiente" && viaje.monto > 0) {
                holder.btnPagar.visibility = View.VISIBLE
            } else {
                holder.btnPagar.visibility = View.GONE
            }

            holder.btnPagar.setOnClickListener {
                val viajeId = viaje.id
                val clienteId = auth.currentUser?.uid ?: return@setOnClickListener

                // Actualizar viaje como pagado
                db.collection("viajes").document(viajeId)
                    .update(mapOf("pagoEstado" to "pagado", "estado" to "completado"))
                    .addOnSuccessListener {
                        // Registrar ganancia al conductor
                        val ganancia = hashMapOf(
                            "viajeId" to viajeId,
                            "monto" to viaje.monto,
                            "fecha" to Date()
                        )

                        db.collection("users")
                            .document(viaje.conductorId)
                            .collection("ganancias")
                            .add(ganancia)
                            .addOnSuccessListener {
                                Toast.makeText(holder.itemView.context, "Pago realizado", Toast.LENGTH_SHORT).show()
                                cargarHistorial()
                            }
                            .addOnFailureListener {
                                Toast.makeText(holder.itemView.context, "Epago exitoso", Toast.LENGTH_SHORT).show() //
                            }
                    }
                    .addOnFailureListener {
                        Toast.makeText(holder.itemView.context, "Error al pagar", Toast.LENGTH_SHORT).show()
                    }
            }
        }

        override fun getItemCount() = viajes.size
    }

    override fun onResume() {
        super.onResume()
        cargarHistorial()
    }
}
