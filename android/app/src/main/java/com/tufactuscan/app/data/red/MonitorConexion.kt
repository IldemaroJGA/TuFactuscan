package com.tufactuscan.app.data.red

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Indica si el dispositivo tiene conexión a internet.
 *
 * Uso: [conectado] es un Flow que emite true o false cada vez que cambia
 * (modo avión, wifi, datos). El listado lo usa para mostrar el aviso
 * «Sin conexión». Que haya red no garantiza que el servidor responda: eso
 * se ve al sincronizar.
 */
class MonitorConexion(context: Context) {

    private val conectividad = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    val conectado: Flow<Boolean> = callbackFlow {
        val aviso = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(true) }
            override fun onLost(network: Network) { trySend(hayRed()) }
            override fun onUnavailable() { trySend(false) }
        }
        trySend(hayRed())
        conectividad.registerDefaultNetworkCallback(aviso)
        awaitClose { conectividad.unregisterNetworkCallback(aviso) }
    }.distinctUntilChanged()

    /** Comprueba ahora mismo si la red activa tiene acceso a internet. */
    private fun hayRed(): Boolean {
        val capacidades = conectividad.getNetworkCapabilities(conectividad.activeNetwork) ?: return false
        return capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
