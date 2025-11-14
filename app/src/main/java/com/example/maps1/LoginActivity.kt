package com.example.maps1

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.maps1.databinding.ActivityLoginBinding
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Inicializar Firebase Auth
        auth = FirebaseAuth.getInstance()

        // Verificar si ya hay una sesión activa
        if (auth.currentUser != null) {
            // Si ya está logueado, ir directamente a MainActivity
            irAMainActivity()
            return
        }

        setupListeners()
    }

    private fun setupListeners() {
        // Botón de login
        binding.btnLogin.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()

            if (validarCampos(email, password)) {
                loginUser(email, password)
            }
        }

        // Texto para registrarse (opcional por ahora)
        binding.tvRegistrar.setOnClickListener {
            Toast.makeText(this, "Función de registro próximamente", Toast.LENGTH_SHORT).show()
            // Aquí puedes crear un RegistroActivity más adelante
            // startActivity(Intent(this, RegistroActivity::class.java))
        }
    }

    private fun validarCampos(email: String, password: String): Boolean {
        // Validar email vacío
        if (email.isEmpty()) {
            binding.etEmail.error = "Ingrese su email"
            binding.etEmail.requestFocus()
            return false
        }

        // Validar formato de email
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = "Email inválido"
            binding.etEmail.requestFocus()
            return false
        }

        // Validar password vacío
        if (password.isEmpty()) {
            binding.etPassword.error = "Ingrese su contraseña"
            binding.etPassword.requestFocus()
            return false
        }

        // Validar longitud mínima de password
        if (password.length < 6) {
            binding.etPassword.error = "La contraseña debe tener al menos 6 caracteres"
            binding.etPassword.requestFocus()
            return false
        }

        return true
    }

    private fun loginUser(email: String, password: String) {
        // Deshabilitar botón mientras se procesa
        binding.btnLogin.isEnabled = false
        binding.btnLogin.text = "Iniciando sesión..."

        // Intentar login con Firebase
        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->
                // Rehabilitar botón
                binding.btnLogin.isEnabled = true
                binding.btnLogin.text = "Iniciar Sesión"

                if (task.isSuccessful) {
                    // Login exitoso
                    Toast.makeText(
                        this,
                        "¡Bienvenido!",
                        Toast.LENGTH_SHORT
                    ).show()

                    irAMainActivity()
                } else {
                    // Error en login
                    val errorMessage = when {
                        task.exception?.message?.contains("no user record") == true ->
                            "Usuario no encontrado"
                        task.exception?.message?.contains("password is invalid") == true ->
                            "Contraseña incorrecta"
                        task.exception?.message?.contains("network") == true ->
                            "Error de conexión. Verifica tu internet"
                        else ->
                            "Error: ${task.exception?.message}"
                    }

                    Toast.makeText(
                        this,
                        errorMessage,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }

    private fun irAMainActivity() {
        val intent = Intent(this, MainActivity::class.java)
        // Limpiar el stack de activities para que no pueda volver atrás al login
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    override fun onStart() {
        super.onStart()
        // Verificar sesión cada vez que la activity se hace visible
        if (auth.currentUser != null) {
            irAMainActivity()
        }
    }
}