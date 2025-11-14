package com.example.maps1

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.maps1.databinding.ActivityHistorialGananciasBinding
import com.example.maps1.models.Viaje
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.*

class HistorialGananciasActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHistorialGananciasBinding
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityHistorialGananciasBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Inicializar Firebase
        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        // Cargar ganancias al iniciar
        cargarGanancias()

        // Botón actualizar
        binding.btnActualizar.setOnClickListener {
            cargarGanancias()
        }
    }

    private fun cargarGanancias() {
        val conductorId = auth.currentUser?.uid

        if (conductorId == null) {
            Toast.makeText(this, "Error: No autenticado", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Mostrar loading
        binding.progressBar.visibility = View.VISIBLE
        binding.llContenido.visibility = View.GONE

        // Consultar todos los viajes completados del conductor
        db.collection("viajes")
            .whereEqualTo("conductorId", conductorId)
            .whereEqualTo("estado", "completado")
            .get()
            .addOnSuccessListener { documents ->
                binding.progressBar.visibility = View.GONE
                binding.llContenido.visibility = View.VISIBLE

                val viajes = documents.mapNotNull { doc ->
                    doc.toObject(Viaje::class.java)
                }

                calcularYMostrarGanancias(viajes)
            }
            .addOnFailureListener { e ->
                binding.progressBar.visibility = View.GONE
                binding.llContenido.visibility = View.VISIBLE

                Toast.makeText(
                    this,
                    "Error al cargar ganancias: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()

                // Mostrar valores en cero
                mostrarGananciasVacias()
            }
    }

    private fun calcularYMostrarGanancias(viajes: List<Viaje>) {
        val ahora = Calendar.getInstance()

        // ========== CONFIGURAR FECHAS LÍMITE ==========

        // Inicio del día actual (hoy a las 00:00:00)
        val inicioHoy = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Inicio de la semana actual (lunes a las 00:00:00)
        val inicioSemana = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)

            // Si hoy es domingo, retroceder una semana
            if (ahora.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
                add(Calendar.WEEK_OF_YEAR, -1)
            }
        }

        // Inicio del mes actual (día 1 a las 00:00:00)
        val inicioMes = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // ========== VARIABLES PARA ACUMULAR ==========

        var gananciaDiaria = 0.0
        var viajesHoy = 0

        var gananciaSemanal = 0.0
        var viajesSemana = 0

        var gananciaMensual = 0.0
        var viajesMes = 0

        var gananciaTotal = 0.0
        var totalViajes = 0

        // ========== CALCULAR GANANCIAS ==========

        for (viaje in viajes) {
            val fechaViaje = viaje.fecha?.toDate() ?: continue
            val calViaje = Calendar.getInstance().apply { time = fechaViaje }
            val monto = viaje.monto

            // Ganancia total
            gananciaTotal += monto
            totalViajes++

            // Ganancia diaria (hoy)
            if (!calViaje.before(inicioHoy)) {
                gananciaDiaria += monto
                viajesHoy++
            }

            // Ganancia semanal (esta semana)
            if (!calViaje.before(inicioSemana)) {
                gananciaSemanal += monto
                viajesSemana++
            }

            // Ganancia mensual (este mes)
            if (!calViaje.before(inicioMes)) {
                gananciaMensual += monto
                viajesMes++
            }
        }

        // ========== CALCULAR PROMEDIO ==========

        val promedioViaje = if (totalViajes > 0) {
            gananciaTotal / totalViajes
        } else {
            0.0
        }

        // ========== MOSTRAR EN UI ==========

        // Ganancia diaria
        binding.tvGananciaDiaria.text = "S/. ${String.format("%.2f", gananciaDiaria)}"
        binding.tvViajesHoy.text = "$viajesHoy viajes"

        // Ganancia semanal
        binding.tvGananciaSemanal.text = "S/. ${String.format("%.2f", gananciaSemanal)}"
        binding.tvViajesSemana.text = "$viajesSemana viajes"

        // Ganancia mensual
        binding.tvGananciaMensual.text = "S/. ${String.format("%.2f", gananciaMensual)}"
        binding.tvViajesMes.text = "$viajesMes viajes"

        // Resumen general
        binding.tvTotalViajes.text = totalViajes.toString()
        binding.tvPromedioViaje.text = "S/. ${String.format("%.2f", promedioViaje)}"

        // ========== MENSAJE DE CONFIRMACIÓN ==========

        if (totalViajes > 0) {
            Toast.makeText(
                this,
                "✓ Datos actualizados correctamente",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(
                this,
                "No hay viajes completados aún",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun mostrarGananciasVacias() {
        // Mostrar todo en cero
        binding.tvGananciaDiaria.text = "S/. 0.00"
        binding.tvViajesHoy.text = "0 viajes"

        binding.tvGananciaSemanal.text = "S/. 0.00"
        binding.tvViajesSemana.text = "0 viajes"

        binding.tvGananciaMensual.text = "S/. 0.00"
        binding.tvViajesMes.text = "0 viajes"

        binding.tvTotalViajes.text = "0"
        binding.tvPromedioViaje.text = "S/. 0.00"
    }

    override fun onResume() {
        super.onResume()
        // Recargar ganancias cuando volvemos a la actividad
        cargarGanancias()
    }
}