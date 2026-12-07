package com.tufactuscan.app.data.sesion

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Los tres estados posibles de la sesión. */
sealed interface EstadoSesion {
    data object Cargando : EstadoSesion
    data object SinSesion : EstadoSesion
    data class Activa(val sesion: Sesion) : EstadoSesion
}

/** Archivo de preferencias donde se guarda la sesión (uno por app). */
private val Context.almacenSesion by preferencesDataStore(name = "sesion")

/**
 * Guarda la sesión en el dispositivo para no tener que iniciar sesión cada vez.
 *
 * Uso: [sesion] es un flujo que siempre contiene la sesión actual (o null).
 * Las pantallas lo observan: cuando cambia a null (cerrar sesión o token
 * caducado), la navegación vuelve al login automáticamente.
 *
 * Se usa DataStore, la forma recomendada por Android para guardar datos
 * pequeños de configuración. El token caduca a las 8 horas en el servidor.
 */
class SesionRepository(private val context: Context, ambito: CoroutineScope) {

    private object Claves {
        val TOKEN = stringPreferencesKey("token")
        val NOMBRE = stringPreferencesKey("nombre")
        val EMAIL = stringPreferencesKey("email")
        val ROL = stringPreferencesKey("rol")
        val EMPRESA = stringPreferencesKey("empresa")
        val EMPRESA_NIF = stringPreferencesKey("empresaNif")
        val EMPRESA_CP = stringPreferencesKey("empresaCodigoPostal")
        val EMPRESA_MUNICIPIO = stringPreferencesKey("empresaMunicipio")
    }

    /** Lee la sesión guardada (sin el token, que se comprueba aparte). */
    private fun leer(prefs: androidx.datastore.preferences.core.Preferences, token: String) = Sesion(
        token = token,
        nombre = prefs[Claves.NOMBRE].orEmpty(),
        email = prefs[Claves.EMAIL].orEmpty(),
        rol = prefs[Claves.ROL].orEmpty(),
        empresaNombre = prefs[Claves.EMPRESA].orEmpty(),
        empresaNif = prefs[Claves.EMPRESA_NIF].orEmpty(),
        empresaCodigoPostal = prefs[Claves.EMPRESA_CP].orEmpty(),
        empresaMunicipio = prefs[Claves.EMPRESA_MUNICIPIO].orEmpty()
    )

    /** Sesión actual; null si no hay ninguna. Se lee del disco al arrancar la app. */
    val sesion: StateFlow<Sesion?> = context.almacenSesion.data
        .map { prefs ->
            val token = prefs[Claves.TOKEN] ?: return@map null
            leer(prefs, token)
        }
        .stateIn(ambito, SharingStarted.Eagerly, null)

    /**
     * Estado de la sesión para decidir qué pantalla mostrar al arrancar.
     * Empieza en [EstadoSesion.Cargando] mientras se lee el disco, para no
     * enseñar el login un instante a quien ya tenía la sesión iniciada.
     */
    val estado: StateFlow<EstadoSesion> = context.almacenSesion.data
        .map { prefs ->
            val token = prefs[Claves.TOKEN]
            if (token == null) EstadoSesion.SinSesion
            else EstadoSesion.Activa(leer(prefs, token))
        }
        .stateIn(ambito, SharingStarted.Eagerly, EstadoSesion.Cargando)

    /** Token actual (lo usa el interceptor de Retrofit en cada petición). */
    val tokenActual: String? get() = sesion.value?.token

    /** Guarda la sesión tras un login correcto. */
    suspend fun guardar(nueva: Sesion) {
        context.almacenSesion.edit { prefs ->
            prefs[Claves.TOKEN] = nueva.token
            prefs[Claves.NOMBRE] = nueva.nombre
            prefs[Claves.EMAIL] = nueva.email
            prefs[Claves.ROL] = nueva.rol
            prefs[Claves.EMPRESA] = nueva.empresaNombre
            prefs[Claves.EMPRESA_NIF] = nueva.empresaNif
            prefs[Claves.EMPRESA_CP] = nueva.empresaCodigoPostal
            prefs[Claves.EMPRESA_MUNICIPIO] = nueva.empresaMunicipio
        }
    }

    /** Borra la sesión (cerrar sesión o token caducado). */
    suspend fun cerrar() {
        context.almacenSesion.edit { it.clear() }
    }
}
