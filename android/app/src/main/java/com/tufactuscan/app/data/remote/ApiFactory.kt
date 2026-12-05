package com.tufactuscan.app.data.remote

import com.tufactuscan.app.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Construye el cliente Retrofit que habla con el backend.
 *
 * Uso: ApiFactory.crear { sesion.token } devuelve una implementación de
 * [TuFactuScanApi] lista para usar. La URL del servidor sale de
 * BuildConfig.API_URL (definida en app/build.gradle.kts).
 */
object ApiFactory {

    fun crear(tokenActual: () -> String?): TuFactuScanApi {
        // En depuración se escriben las peticiones y respuestas en Logcat (sin el cuerpo de las imágenes)
        val registro = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY
                    else HttpLoggingInterceptor.Level.NONE
            redactHeader("Authorization")   // nunca mostrar el token en el log
        }

        val cliente = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenActual))
            .addInterceptor(registro)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_URL)
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(TuFactuScanApi::class.java)
    }
}
