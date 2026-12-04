package com.example.pathly

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import kotlinx.coroutines.launch
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.lifecycleScope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider

class MainActivity : AppCompatActivity() {

    private lateinit var etCorreo: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnInicio: Button
    private lateinit var dbHelper: DatabaseHelper

    // CREDENCIALES DE LOS PROVEEDORES
    private lateinit var auth: FirebaseAuth
    private lateinit var credentialManager: CredentialManager
    private lateinit var btnGoogle: ImageButton
    private lateinit var btnTwitter: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        val tvCrearCuenta = findViewById<TextView>(R.id.tvCrearCuenta)

        etCorreo = findViewById(R.id.etCorreo)
        etPassword = findViewById(R.id.etPassword)
        btnInicio = findViewById(R.id.btnIniciar)

        dbHelper = DatabaseHelper(this)

        btnGoogle = findViewById(R.id.btnGoogle)
        btnTwitter = findViewById(R.id.btnTwitter)

        auth = FirebaseAuth.getInstance()
        credentialManager = CredentialManager.create(this)

        // INICIO DE SESION TRADICIONAL
        btnInicio.setOnClickListener {
            iniciarSesion()
        }

        // INICIO DE SESION CON GOOGLE
        btnGoogle.setOnClickListener {
            iniciarSesionGoogle()
        }

        // INICIO DE SESION CON TWITTER
        btnTwitter.setOnClickListener {
            iniciarSesionTwitter()
        }

        // CREAR CUENTA
        tvCrearCuenta.setOnClickListener {
            val intent = Intent(
                this,
                RegisterActivity::class.java
            )
            startActivity(intent)
        }
    }

    // METODO PARA INICIAR SESION CON SQLITE
    private fun iniciarSesion() {

        val correo = etCorreo.text.toString().trim()
        val pass = etPassword.text.toString().trim()

        if (correo.isEmpty() || pass.isEmpty()) {

            Toast.makeText(
                this,
                "Completa todos los campos",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        val resultado = dbHelper.IniciarSesion(correo, pass)

        if (resultado) {

            Toast.makeText(
                this,
                "Bienvenido usuario",
                Toast.LENGTH_SHORT
            ).show()

            val intent = Intent(
                this,
                PrincipalActivity::class.java
            )

            startActivity(intent)
            finish()

        } else {

            Toast.makeText(
                this,
                "Error al iniciar sesión",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // METODO PARA AUTENTICAR EN FIREBASE
    private fun autenticarFirebase(idToken: String) {

        val credencialFirebase =
            GoogleAuthProvider.getCredential(idToken, null)

        auth.signInWithCredential(credencialFirebase)
            .addOnCompleteListener(this) { inicio ->

                if (inicio.isSuccessful) {

                    val usuario = auth.currentUser

                    Toast.makeText(
                        this,
                        "Bienvenido ${usuario?.displayName}",
                        Toast.LENGTH_SHORT
                    ).show()

                    val intent = Intent(
                        this,
                        PrincipalActivity::class.java
                    )

                    startActivity(intent)
                    finish()

                } else {

                    Toast.makeText(
                        this,
                        "Error al iniciar con Firebase",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
    }

    // METODO PARA PROCESAR LA CREDENCIAL DE GOOGLE
    private fun procesarCredencial(credential: Credential) {

        if (credential is CustomCredential &&
            credential.type ==
            GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {

            try {

                val credencialGoogle =
                    GoogleIdTokenCredential.createFrom(
                        credential.data
                    )

                autenticarFirebase(credencialGoogle.idToken)

            } catch (e: GoogleIdTokenParsingException) {

                Toast.makeText(
                    this,
                    "Credenciales incorrectas",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // METODO PARA INICIAR SESION CON GOOGLE
    private fun iniciarSesionGoogle() {

        val inicioGoogle = GetSignInWithGoogleOption.Builder(
            getString(R.string.default_web_client_id)
        ).build()

        val solicitud = GetCredentialRequest.Builder()
            .addCredentialOption(inicioGoogle)
            .build()

        lifecycleScope.launch {

            try {

                val resultado = credentialManager.getCredential(
                    context = this@MainActivity,
                    request = solicitud
                )

                procesarCredencial(resultado.credential)

            } catch (e: GetCredentialException) {

                Toast.makeText(
                    this@MainActivity,
                    "Error: ${e.javaClass.simpleName} - ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // METODO PARA INICIAR SESION CON TWITTER
    private fun iniciarSesionTwitter() {

        val proveedor = OAuthProvider.newBuilder("twitter.com")

        val resultadoPendiente = auth.pendingAuthResult

        if (resultadoPendiente != null) {

            resultadoPendiente
                .addOnSuccessListener {

                    val usuario = auth.currentUser

                    Toast.makeText(
                        this,
                        "Bienvenido ${usuario?.displayName}",
                        Toast.LENGTH_SHORT
                    ).show()

                    val intent = Intent(
                        this,
                        PrincipalActivity::class.java
                    )

                    startActivity(intent)
                    finish()
                }
                .addOnFailureListener { error ->

                    mostrarErrorTwitter(error)
                }

        } else {

            auth.startActivityForSignInWithProvider(
                this,
                proveedor.build()
            )
                .addOnSuccessListener {

                    val usuario = auth.currentUser

                    Toast.makeText(
                        this,
                        "Bienvenido ${usuario?.displayName}",
                        Toast.LENGTH_SHORT
                    ).show()

                    val intent = Intent(
                        this,
                        PrincipalActivity::class.java
                    )

                    startActivity(intent)
                    finish()
                }
                .addOnFailureListener { error ->

                    mostrarErrorTwitter(error)
                }
        }
    }

    // MOSTRAR ERROR COMPLETO DE TWITTER
    private fun mostrarErrorTwitter(error: Exception) {

        Log.e(
            "ERROR_TWITTER",
            "Error de autenticación",
            error
        )

        AlertDialog.Builder(this)
            .setTitle("Error con Twitter")
            .setMessage(error.toString())
            .setPositiveButton("Aceptar", null)
            .show()
    }

    // METODO PARA MANTENER LAS SESIONES ACTIVAS
    override fun onStart() {
        super.onStart()

        val usuarioActual = auth.currentUser

        if (usuarioActual != null) {

            val intent = Intent(
                this,
                PrincipalActivity::class.java
            )

            startActivity(intent)
            finish()
        }
    }
}