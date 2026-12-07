package com.tufactuscan.app

import android.app.Application

/**
 * Clase Application de TuFactuScan: se crea antes que cualquier pantalla.
 *
 * Uso: crea el [AppContainer] una única vez. Desde una pantalla se obtiene con
 * (context.applicationContext as TuFactuScanApp).contenedor
 * Está registrada en AndroidManifest.xml (android:name=".TuFactuScanApp").
 */
class TuFactuScanApp : Application() {

    lateinit var contenedor: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        contenedor = AppContainer(this)
        // Al abrir la app se envía lo que hubiera pendiente (cuando haya conexión)
        contenedor.programadorSync.programar()
    }
}
