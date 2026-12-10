# TuFactuScan

Aplicación para que una pequeña empresa digitalice las facturas y los albaranes que recibe en papel o en PDF. Los documentos se escanean con la tablet o el móvil, se leen con OCR en el propio dispositivo y la app funciona también sin conexión: lo guardado se envía al servidor cuando vuelve la red.

Proyecto final del ciclo de Desarrollo de Aplicaciones Multiplataforma (DAM) en ILERNA. **Estado: terminado (diciembre de 2026), con 208 de 208 pruebas superadas.**

## Qué hace

- **Captura:** escanea con la cámara (detecta los bordes y endereza el papel) o sube un PDF.
- **Lectura automática:** el OCR, que se ejecuta en el dispositivo, extrae el proveedor, el NIF, el número, la fecha y los importes. Las facturas no se envían a servicios externos para leerlas.
- **Revisión:** el usuario confirma o corrige los datos antes de guardar. La app avisa si base + IVA no coincide con el total y comprueba que la factura está a nombre de su empresa.
- **Albaranes y facturas:** el administrador vincula los albaranes con su factura y la app indica si los importes cuadran.
- **Sin conexión:** se puede consultar, escanear y guardar sin red; los documentos pendientes se envían solos al recuperarla.
- **Multiempresa y roles:** cada empresa solo ve sus datos. Hay dos roles, administrador y empleado.
- **Alta y administración:** un cliente nuevo se registra desde la app y gestiona sus usuarios, sus proveedores y los datos de su empresa, con historial de los cambios fiscales.
- **Seguridad:** tokens JWT, contraseñas con BCrypt, límite de peticiones y registro de seguridad.

| Pieza | Tecnología | Carpeta |
| --- | --- | --- |
| App | Android, Kotlin y Jetpack Compose (Android 8.0 o superior) | `android/` |
| Servidor | API REST en Java 21 con Spring Boot | `backend/` |
| Base de datos | MySQL 8.4 en Docker | `database/` |
| Documentación | Análisis, diseño, pruebas y memoria | `docs/` |

---

## Instalación

Funciona igual en Windows, macOS y Linux. No hay que configurar nada: solo arrancar el servidor e instalar la app.

### Requisitos

- **Docker Desktop**, en marcha. No hace falta instalar Java ni MySQL: el servidor también se ejecuta en Docker.
- **Android Studio**, para el emulador.
- Los puertos **3306** y **8080** libres. Si el ordenador tiene un MySQL instalado, hay que pararlo antes.
- La APK de la app, `TuFactuScan_APK.zip`. Se entrega junto al proyecto y no está en el repositorio; también se puede generar desde el código (ver [Desarrollo](#desarrollo)).

### 1. Arrancar el servidor

Abre una terminal en la carpeta del proyecto y ejecuta:

```
docker compose --profile completo up -d --build
```

La primera vez tarda unos minutos, porque descarga las imágenes y compila el servidor. Para ver si ya está listo:

```
docker compose ps
```

Tiene que aparecer `tufactuscan-mysql` como **healthy** y `tufactuscan-backend` como **running**. Para comprobar que responde, abre `http://localhost:8080/swagger-ui.html` en el navegador.

Al arrancar por primera vez se crean las tablas (`database/01_schema.sql`), se cargan los datos de prueba (`database/02_datos_prueba.sql`) y se crean los usuarios de prueba. Los scripts `04` y `05` solo sirven para actualizar bases de datos antiguas; en una instalación nueva no hacen falta.

### 2. Instalar la app en el emulador

1. En Android Studio, abre **Device Manager**, crea un dispositivo (se recomienda una tablet) y arráncalo. Debe usar una imagen **con Google Play**: el escáner de documentos de la app necesita los servicios de Google.
2. Descomprime `TuFactuScan_APK.zip` y arrastra `TuFactuScan-1.0.apk` sobre la ventana del emulador.

La app se conecta sola al servidor: el emulador llega al ordenador por la dirección `10.0.2.2`.

### 3. Entrar en la app

| Usuario | Contraseña | Rol |
| --- | --- | --- |
| admin@tallergotera.es | Admin1234! | Administrador |
| empleado@tallergotera.es | Empleado1234! | Empleado |
| lahuerta@email.es | Huerta1234! | Administrador de otra empresa |

Son usuarios de prueba que se crean al arrancar. Para probar el escáner sin cámara, arrastra `docs/pruebas/factura-prueba-recambios-norte.pdf` al emulador e impórtalo desde la app con «Subir PDF».

### Problemas frecuentes

| Problema | Solución |
| --- | --- |
| La app dice que no hay conexión al iniciar sesión | Comprueba con `docker compose ps` que el servidor está en marcha y abre `http://localhost:8080/swagger-ui.html`. |
| El servidor no arranca | Mira el error con `docker compose logs backend`. |
| MySQL no arranca porque el puerto 3306 está ocupado | Para el MySQL instalado en el ordenador. |
| El escáner no se abre | El emulador no tiene los servicios de Google. Crea un dispositivo nuevo con una imagen **«Google Play»**. |
| Empezar de cero | `docker compose --profile completo down -v` borra todos los datos; después repite el paso 1. |

### Detener todo

```
docker compose --profile completo down
```

Los datos se conservan para la próxima vez.

### Seguridad en un servidor real

La instalación usa valores de demostración para que funcione sin configurar nada.
En un servidor real hay que crear un fichero `.env` a partir de `.env.example` con una clave `JWT_SECRETO` propia y una contraseña de MySQL nueva, poner `DATOS_INICIALES=false` y servir la API por HTTPS.

---

## Pruebas

El proyecto tiene **208 pruebas, todas superadas**: de la base de datos, de la API y manuales de la app. El detalle de cada una, con su resultado esperado y obtenido, las incidencias y las capturas, está en el [registro de pruebas](docs/pruebas/registro-pruebas.md) (también en Word y PDF en la misma carpeta).

Las pruebas de la API son scripts de PowerShell. Con el servidor en marcha, desde la carpeta `backend`:

```
powershell -ExecutionPolicy Bypass -File pruebas\prueba-seguridad.ps1
```

Los demás se ejecutan igual: `prueba-bloque3`, `prueba-bloque4`, `prueba-registro`, `prueba-desactivado`, `prueba-empresa` y, la última, `prueba-limite`. Hay que **dejar un minuto entre uno y otro**: lanzados seguidos, el límite de peticiones los bloquea igual que bloquearía un ataque.

---

## Desarrollo

Para trabajar en el código en lugar de solo instalarlo:

- **Base de datos sola:** `docker compose up -d` arranca únicamente MySQL (`localhost:3306`, usuario `root`, contraseña `root_dev_2026`, base de datos `tufactuscan`).
- **Servidor:** abre `backend/` en IntelliJ IDEA y ejecuta `TuFactuScanApplication`. Detén antes el contenedor del servidor si está en marcha, porque los dos usan el puerto 8080. Más detalles en [`backend/README.md`](backend/README.md).
- **App:** abre `android/` en Android Studio y ejecútala sobre el emulador. Para una tablet física, cambia `API_URL` en `android/app/build.gradle.kts` por la IP del ordenador en la red local.
- **Generar la APK:** desde `android/`, `./gradlew assembleDebug` (en Windows, `.\gradlew.bat assembleDebug`). Queda en `android/app/build/outputs/apk/debug/app-debug.apk`.

> Se entrega la versión *debug* porque el servidor local funciona por HTTP. La versión *release* solo admite conexiones HTTPS, pensada para un servidor real con certificado.

---

## Documentación

| Documento | Dónde |
| --- | --- |
| Memoria del proyecto (plantilla de ILERNA) | [`docs/memoria/`](docs/memoria/) |
| Registro de pruebas | [`docs/pruebas/registro-pruebas.md`](docs/pruebas/registro-pruebas.md) |
| Análisis, diseño y decisiones de cada fase | [`docs/`](docs/README.md) |
| API REST, con todos sus endpoints | `http://localhost:8080/swagger-ui.html` con el servidor en marcha |

## Autor

Ildemaro Gotera · CFGS Desarrollo de Aplicaciones Multiplataforma · ILERNA, 2026.
