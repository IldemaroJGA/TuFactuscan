package com.tufactuscan.app.data.remote

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Añade la cabecera "Authorization: Bearer <token>" a cada petición.
 *
 * Uso: se registra en el cliente OkHttp (ver [ApiFactory]). Recibe una
 * función que devuelve el token actual, para no depender de cómo se guarda.
 * Si no hay sesión (token null), la petición sale sin cabecera, como el login.
 */
class AuthInterceptor(private val tokenActual: () -> String?) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val token = tokenActual()
        val peticion = if (token.isNullOrBlank()) {
            chain.request()
        } else {
            chain.request().newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        }
        return chain.proceed(peticion)
    }
}
