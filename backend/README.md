# TuFactuScan · Backend

API REST y, más adelante, panel web de TuFactuScan, hechos con Spring Boot 4.1 y Java 21 o superior.

## Estructura modular

Cada paquete agrupa todo lo de una parte del negocio. Cuando se añadan los controladores y servicios, irán dentro de su módulo.

```
src/main/java/com/tufactuscan/
├── TuFactuScanApplication.java   Punto de entrada
├── comun/
│   ├── config/                   Cifrado de contraseñas (BCrypt)
│   ├── seguridad/                Spring Security, JWT, usuario actual, respuestas 401/403
│   ├── error/                    Formato común de errores y manejador global
│   └── dto/                      Respuesta paginada común
├── auth/                         Login (POST /api/auth/login) y GET /api/auth/me
├── empresa/                      Empresa + repositorio
├── usuario/                      Usuario, Rol, repositorio, servicio y GET /api/usuarios (ADMIN)
├── proveedor/                    Proveedor, repositorio, servicio y controlador (CRUD + búsqueda por NIF)
├── documento/                    Documentos: filtros, permisos, estado, vinculación de albaranes
├── inicio/                       Usuarios de prueba creados al arrancar
└── estado/                       GET /api/estado (diagnóstico)
```

## Ejecutar en desarrollo

1. Arranca MySQL desde la raíz del proyecto: `docker compose up -d`.
2. Abre la carpeta `backend` en IntelliJ IDEA: *File › Open*, elige `backend/pom.xml` y luego *Open as Project*.
3. Espera a que Maven descargue las dependencias (barra inferior).
4. Ejecuta `TuFactuScanApplication` con el botón ▶.
5. Abre `http://localhost:8080/api/estado`.

## Usuarios de prueba

Se crean solos al arrancar. Son solo para desarrollo.

| Email | Contraseña | Rol | Empresa |
| --- | --- | --- | --- |
| admin@tallergotera.es | Admin1234! | ADMIN | Taller Mecánico Gotera S.L. |
| empleado@tallergotera.es | Empleado1234! | EMPLEADO | Taller Mecánico Gotera S.L. |
| lahuerta@email.es | Huerta1234! | ADMIN | Frutería La Huerta |

## Fase 2: bloques

| Bloque | Contenido | Estado |
| --- | --- | --- |
| 1 | Esqueleto, conexión a MySQL, entidades JPA, repositorios | Validado |
| 2 | Seguridad: login, JWT, roles, aislamiento por empresa | Validado |
| 3 | Endpoints de proveedores, documentos y vinculación | Validado |
| 4 | A+B: subida de imágenes y PDF, sincronización sin conexión · C+D: Swagger, Docker | A+B validado · C+D en validación |

## Probar la seguridad (bloque 2)

Con el backend arrancado, desde la carpeta `backend`:

```powershell
powershell -ExecutionPolicy Bypass -File pruebas\prueba-seguridad.ps1
```

Deben salir 11 comprobaciones en verde.

## Probar los endpoints (bloques 3 y 4 y registro)

```powershell
powershell -ExecutionPolicy Bypass -File pruebas\prueba-bloque3.ps1
powershell -ExecutionPolicy Bypass -File pruebas\prueba-registro.ps1
powershell -ExecutionPolicy Bypass -File pruebas\prueba-bloque4.ps1
```

Deben salir en verde 40 (bloque 3), 19 (registro) y 26 (bloque 4: ficheros y sincronización) comprobaciones. Se pueden repetir: lo que crean lo borran o lo desactivan al terminar.

## Límite de peticiones (contra abusos)

Cada petición a `/api` gasta una «ficha» de un cubo que se rellena con el tiempo (algoritmo *token bucket*, paquete `comun/limite`). Si el cubo se vacía, la API responde **429 Too Many Requests** con la cabecera `Retry-After` (segundos que hay que esperar).

| Tipo | Rutas | Límite | Se cuenta por |
| --- | --- | --- | --- |
| Pública | `POST /api/auth/login`, `POST /api/auth/registro` | 20 / minuto | IP |
| Subida | `POST /api/sync/subir`, `POST /api/documentos/{id}/ficheros` | 30 / minuto | Usuario |
| General | resto de `/api` | 120 / minuto | Usuario (o IP sin sesión) |

Los contadores están en memoria (válido para un único servidor). Detrás de ngrok hay que poner `LIMITE_CONFIAR_PROXY=true` para usar la IP real de `X-Forwarded-For`; en desarrollo se deja en `false` para que nadie pueda falsificar esa cabecera.

Para probarlo (ejecútalo **el último**, porque deja el login bloqueado desde tu IP durante unos segundos):

```powershell
powershell -ExecutionPolicy Bypass -File pruebas\prueba-limite.ps1
```

## Usuario desactivado y registro de seguridad

- **Corte inmediato.** `FiltroUsuarioActivo` comprueba en cada petición que el usuario del token sigue activo (con una memoria de 30 s para no consultar MySQL cada vez). Al desactivar a alguien desde la API la memoria se borra, así que su token deja de funcionar al momento: **401 `USUARIO_DESACTIVADO`**.
- **Registro de seguridad.** `RegistroSeguridad` escribe en `logs/seguridad.log` (un fichero por día, se guardan 30 días) los logins correctos y fallidos, las altas de empresa, los 429, los 403, los accesos de usuarios desactivados y los cambios de estado, rol y contraseña. Ejemplo:

  ```
  2026-12-07 10:15:02 | LOGIN_FALLIDO        | email=ana@empresa.es | ip=83.45.12.7
  ```

  Contiene datos personales (correo e IP): la carpeta `logs/` está en `.gitignore` y en Docker va al volumen `logs_data`.

Para probarlo:

```powershell
powershell -ExecutionPolicy Bypass -File pruebas\prueba-desactivado.ps1
```

## Documentación de la API (Swagger)

Con el backend arrancado, abre `http://localhost:8080/swagger-ui.html`. Para probar las rutas protegidas:

1. Ejecuta `POST /api/auth/login` («Try it out») con un usuario de prueba y copia el `token`.
2. Pulsa **Authorize**, pega el token y acepta.

La definición OpenAPI está en `http://localhost:8080/v3/api-docs`. Se desactiva con `SWAGGER_ACTIVO=false`.

## Despliegue con Docker (todo en contenedores)

Desde la raíz del proyecto:

1. Crea el fichero de secretos: `copy .env.example .env` y cambia `JWT_SECRETO` por una clave aleatoria de al menos 32 caracteres.
2. **Detén el backend de IntelliJ** (los dos usan el puerto 8080).
3. Arranca MySQL y el backend: `docker compose --profile completo up -d --build`. La primera vez tarda unos minutos, porque Maven descarga las dependencias dentro de la imagen.
4. Comprueba `http://localhost:8080/api/estado` y el registro con `docker compose logs -f backend`.

Para volver al modo de desarrollo: `docker compose --profile completo stop backend` y arranca de nuevo el backend en IntelliJ.
Las imágenes y PDF subidos se guardan en el volumen `ficheros_data`, que se conserva aunque se recree el contenedor.

## Variables de entorno

| Variable | Por defecto | Uso |
| --- | --- | --- |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | MySQL local de Docker | Conexión a la base de datos |
| `JWT_SECRETO` | Clave de desarrollo | Firma de los tokens. **Obligatorio cambiarla en producción** (mínimo 32 caracteres) |
| `JWT_EXPIRACION_HORAS` | 8 | Duración de la sesión |
| `DATOS_INICIALES` | true | Crear los usuarios de prueba al arrancar |
| `FICHEROS_CARPETA` | `./uploads` | Carpeta de las imágenes y PDF subidos (ignorada por Git) |
| `SWAGGER_ACTIVO` | true | Publicar la documentación Swagger |
| `LIMITE_ACTIVO` | true | Activar el límite de peticiones |
| `LIMITE_CONFIAR_PROXY` | false | Tomar la IP de `X-Forwarded-For` (solo detrás de ngrok) |
| `LIMITE_PUBLICAS`, `LIMITE_SUBIDAS`, `LIMITE_GENERAL` | 20, 30, 120 | Peticiones por minuto de cada tipo |
| `CACHE_USUARIO_SEGUNDOS` | 30 | Segundos que se recuerda si un usuario está activo |
| `LOGS_CARPETA` | `./logs` | Carpeta del registro de seguridad `seguridad.log` |
