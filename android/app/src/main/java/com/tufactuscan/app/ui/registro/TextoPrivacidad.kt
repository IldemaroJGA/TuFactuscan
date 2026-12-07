package com.tufactuscan.app.ui.registro

/**
 * Resumen de la política de privacidad que se muestra en el registro.
 *
 * PROVISIONAL: se sustituirá por el texto definitivo conforme al RGPD y la
 * LOPDGDD cuando se redacte. Si el texto cambia, hay que subir [VERSION]
 * aquí y en el backend (AuthService.VERSION_PRIVACIDAD): el servidor guarda
 * la fecha y la versión que acepta cada usuario.
 */
object TextoPrivacidad {

    const val VERSION = "1.0"

    const val TITULO = "Política de privacidad (resumen)"

    val PARRAFOS = listOf(
        "Versión $VERSION · Texto provisional.",
        "Responsable: TuFactuScan, aplicación desarrollada como Proyecto Final del ciclo de Desarrollo de Aplicaciones Multiplataforma.",
        "Qué datos tratamos: los datos del responsable (nombre, apellidos, cargo, correo) y de la empresa (tipo de empresa, razón social, identificador fiscal, domicilio fiscal, correo y teléfono), y las facturas y albaranes que se escanean.",
        "Para qué: crear y gestionar la cuenta de la empresa, digitalizar sus documentos y comprobar que las facturas están a su nombre.",
        "Base legal: la ejecución del servicio que solicitas al registrarte (art. 6.1.b del RGPD).",
        "Conservación: mientras la cuenta esté activa y, después, durante los plazos legales. El registro de seguridad (accesos) se conserva 30 días.",
        "No se ceden datos a terceros. Los documentos y el texto leído por el OCR se procesan en el propio dispositivo y en el servidor de TuFactuScan.",
        "Derechos: puedes acceder, rectificar, suprimir, oponerte, limitar el tratamiento y pedir la portabilidad de tus datos, y reclamar ante la Agencia Española de Protección de Datos (aepd.es)."
    )
}
