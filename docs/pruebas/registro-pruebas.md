# Registro de pruebas de TuFactuScan

| Dato | Valor |
| --- | --- |
| Proyecto | TuFactuScan, Proyecto Final DAM |
| Autor | Ildemaro Gotera |
| Última actualización | 07/12/2026 |

## Resumen

| Fase y bloque | Qué se prueba | Pruebas | Superadas | Estado |
| --- | --- | --- | --- | --- |
| Fase 1 | Base de datos MySQL | 6 | 6 | Superada |
| Fase 2 · Bloque 1 | Arranque del backend y conexión a la base de datos | 3 | 3 | Superada |
| Fase 2 · Bloque 2 | Seguridad: login, JWT, roles y aislamiento | 11 | 11 | Superada |
| Fase 2 · Bloque 3 | Endpoints: proveedores, documentos, vinculación y usuarios | 40 | 40 | Superada |
| Fase 2 · Bloque 4 | Ficheros, sincronización sin conexión, Swagger y Docker | 31 | 31 | Superada |
| Fase 3 · Registro | Registro de clientes, tipo de empresa, cargo y reglas del NIF | 24 | 24 | Superada |
| Fase 3 · App Android | Pruebas manuales de la app (A1, A2, A3.1, A3.2a, A3.2b, registro y cliente de la factura) | 41 | 41 | Superada |
| Fase 3 · Seguridad | Límite de peticiones (429) | 12 | 12 | Superada |
| Fase 3 · Seguridad | Corte del usuario desactivado y registro de seguridad | 13 | 13 | Superada |
| Fase 3 · Administración | Datos de la empresa: contacto e historial fiscal con trámite protegido | 27 | 27 | Superada |
| **Total** | | **208** | **208** | **Superadas** |

## Entorno de pruebas

| Elemento | Versión o valor |
| --- | --- |
| Sistema operativo | Windows con WSL 2 |
| Docker Desktop | Con contenedor `tufactuscan-mysql` (imagen `mysql:8.4`) |
| JDK | 26 (el proyecto compila para Java 21) |
| Spring Boot | 4.1.1 |
| IDE | IntelliJ IDEA Community |
| Cliente de pruebas | Windows PowerShell (`Invoke-RestMethod`) |
| Emulador Android | Pixel 7 (móvil) y Pixel Tablet (tablet), imagen «Google Play» x86_64 (API 34/35), 2 GB de RAM. Túnel `adb reverse tcp:8080 tcp:8080` |
| Datos | `database/02_datos_prueba.sql` y usuarios creados al arrancar (ver `backend/README.md`) |

---

## Fase 1 · Base de datos

**Objetivo:** comprobar que la base de datos de TuFactuScan guarda bien la
información, calcula correctamente los totales y **rechaza por sí sola los
datos incorrectos**, antes de construir la aplicación encima.

**Entorno:** MySQL en Docker (contenedor `tufactuscan-mysql`), datos de prueba
de `02_datos_prueba.sql`. Credenciales solo de desarrollo.

**Cómo se ejecuta:**
`Get-Content database\03_consultas_validacion.sql | docker exec -i tufactuscan-mysql mysql -uroot -p*** -t`

**Resumen:**  6 de 6 pruebas superadas.

> Las pruebas BD-04, BD-05 y BD-06 son **pruebas negativas**: intentan
> guardar datos incorrectos a propósito. Que MySQL devuelva un error es el
> resultado correcto.

### Estructura
| Id | Prueba | Qué demuestra | Esperado | Obtenido | Estado |
|---|---|---|---|---|---|
| BD-01 | Crear el esquema con `01_schema.sql` | El modelo de datos se instala completo y sin errores | 6 tablas | 6 tablas | ✅ |

### Cálculos de negocio
| Id | Prueba | Qué demuestra | Esperado | Obtenido | Estado |
|---|---|---|---|---|---|
| BD-02 | Una factura cuadra con sus albaranes | Se detecta si lo facturado coincide con lo entregado | F-2026-0153: 605,00 €, 2 albaranes, `cuadra = 1` | Coincide | ✅ |
| BD-03 | Gasto por proveedor y mes | Los informes de gasto suman bien | 605,00 · 145,81 · 774,40 | Coincide | ✅ |

### Protección de los datos (pruebas negativas)
| Id | Prueba | Qué demuestra | Esperado | Obtenido | Estado |
|---|---|---|---|---|---|
| BD-04 | Vincular una factura a otra factura | Solo se pueden vincular albaranes a facturas | Rechazo por `ck_documento_factura` | Error 3819 (regla de validación) | ✅ |
| BD-05 | Guardar un importe negativo | Un error de lectura no puede meter importes imposibles | Rechazo por `ck_documento_importes` | Error 3819 (regla de validación) | ✅ |
| BD-06 | Repetir el NIF de un proveedor en la misma empresa | No puede haber proveedores duplicados | Rechazo por clave duplicada | Error 1062 (valor duplicado) | ✅ |

*Todas las pruebas se ejecutaron el 02/11/2026.*

---

## Fase 2 · Backend (arranque)

**Objetivo:** comprobar que el backend en Spring Boot **arranca, se conecta a
la base de datos de la Fase 1 y responde por HTTP**. Son pruebas de arranque
(*smoke tests*): si fallan, nada de lo que viene después puede funcionar.

**Requisito previo:** el contenedor `tufactuscan-mysql` en marcha (Fase 1).

**Cómo se ejecuta:** ejecutar `TuFactuScanApplication` en IntelliJ y abrir
`http://localhost:8080/api/estado`.

**Resumen:** ✅ 3 de 3 pruebas superadas.

| Id | Prueba | Qué demuestra | Esperado | Obtenido | Estado |
|---|---|---|---|---|---|
| B1-01 | El backend arranca y se conecta a MySQL | La configuración y la conexión a la base de datos son correctas | `Started TuFactuScanApplication` en la consola | Mensaje mostrado, sin errores | ✅ |
| B1-02 | Se crean los usuarios de prueba | Las contraseñas se guardan cifradas con BCrypt, nunca en texto plano | 3 líneas «Usuario de prueba creado» | 3 líneas | ✅ |
| B1-03 | `GET /api/estado` devuelve los totales | La API responde y lee los datos reales de la Fase 1 | `OK` · empresas 2 · usuarios 3 · proveedores 4 · documentos 6 | Respuesta idéntica (ver abajo) | ✅ |

**Respuesta obtenida en B1-03:**
​```json
{"estado":"OK","empresas":2,"usuarios":3,"proveedores":4,"documentos":6}
​```

*Pruebas ejecutadas el 14/11/2026.*

---

## Fase 2 · Bloque 2 · Seguridad

**Objetivo:** comprobar que solo entra quien debe, que cada rol hace solo lo
que le corresponde y que **ninguna empresa puede ver los datos de otra**.

**Cómo se ejecuta:** desde `backend`,
`powershell -ExecutionPolicy Bypass -File pruebas\prueba-seguridad.ps1`
(`Bypass` solo permite ejecutar este script en esta sesión; no cambia la
configuración de Windows).

**Resultado:** ✅ 11 de 11 pruebas superadas (14/11/2026).
**Regresión:** repetidas el 06/12/2026, después de añadir el registro de
clientes: ✅ 11 de 11. Evidencia: `capturas/F2-B2-prueba-seguridad.png`.

> **Códigos HTTP:** 200 = correcto · 400 = petición mal formada ·
> 401 = no autenticado · 403 = autenticado, pero sin permiso

### ¿Quién eres? · Autenticación
| Id | Prueba | Qué demuestra | Esperado | Obtenido | Estado |
|---|---|---|---|---|---|
| B2-01 | `GET /api/estado` sin token | Las rutas públicas siguen accesibles | 200 | 200 | ✅ |
| B2-02 | `GET /api/auth/me` sin token | Las rutas privadas exigen identificarse | 401 | 401 | ✅ |
| B2-03 | Login con contraseña incorrecta | No se entra sin la contraseña correcta | 401 | 401 | ✅ |
| B2-04 | Login con email mal formado | Los datos de entrada se validan | 400 | 400 | ✅ |
| B2-05 | Login del administrador | Un login correcto recibe su token JWT | Token JWT | Token recibido | ✅ |
| B2-06 | `GET /api/auth/me` con token | El token identifica al usuario correcto | 200 + datos del admin | 200 + datos del admin | ✅ |

### ¿Qué puedes hacer? · Permisos por rol
| Id | Prueba | Qué demuestra | Esperado | Obtenido | Estado |
|---|---|---|---|---|---|
| B2-07 | El ADMIN lista los usuarios | El administrador tiene acceso a la gestión | 200 | 200 | ✅ |
| B2-08 | El EMPLEADO lista los usuarios | Un empleado no puede acceder a funciones de administrador | 403 | 403 | ✅ |

### ¿Qué datos puedes ver? · Aislamiento entre empresas
| Id | Prueba | Qué demuestra | Esperado | Obtenido | Estado |
|---|---|---|---|---|---|
| B2-09 | El admin del taller lista los usuarios | Solo ve los de su empresa | 2 usuarios, todos del taller | 2 del taller | ✅ |
| B2-10 | La admin de la frutería lista los usuarios | Solo ve los de su empresa | 1 usuario, de la frutería | 1 de la frutería | ✅ |

### ¿Se puede falsificar? · Integridad del token
| Id | Prueba | Qué demuestra | Esperado | Obtenido | Estado |
|---|---|---|---|---|---|
| B2-11 | Token con la firma manipulada | Un token alterado se detecta y se rechaza | 401 | 401 | ✅ |
---

## Fase 2 · Bloque 3 · Endpoints

**Cómo se ejecuta:** `powershell -ExecutionPolicy Bypass -File pruebas\prueba-bloque3.ps1`, desde `backend`.

**Resultado de la ejecución:** 38 OK, 0 FALLOS (14/11/2026). Repetida el 06/12/2026 con las 2 pruebas nuevas de las reglas del NIF (B3-39 y B3-40): 40 OK, 0 FALLOS. Evidencia: `capturas/F2-B3-prueba-endpoints-1.png` y `capturas/F2-B3-prueba-endpoints-2.png`.

### Proveedores

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| B3-01 | Login de los tres usuarios de prueba | Tres tokens | Coincide | 14/11/2026 | Superada |
| B3-02 | Listar los proveedores del taller | 3 proveedores | Coincide | 14/11/2026 | Superada |
| B3-03 | Buscar un proveedor por NIF (A11111119; antes A11111111, ver INC-08) | Recambios Norte (id 1) | Coincide | 14/11/2026 | Superada |
| B3-04 | Crear un proveedor con un NIF repetido | 409 | Coincide | 14/11/2026 | Superada |
| B3-05 | Crear un proveedor con un NIF mal formado | 400 | Coincide | 14/11/2026 | Superada |
| B3-06 | El empleado crea un proveedor | 201 | Coincide | 14/11/2026 | Superada |
| B3-07 | El empleado borra un proveedor | 403 | Coincide | 14/11/2026 | Superada |
| B3-08 | El admin borra un proveedor | 204 | Coincide | 14/11/2026 | Superada |
| B3-09 | La frutería consulta un proveedor del taller | 404 | Coincide | 14/11/2026 | Superada |
| B3-39 | Crear un proveedor con un NIF de control incorrecto (B12345678) | 400 | Coincide | 06/12/2026 | Superada |
| B3-40 | Crear un proveedor con el NIF de la propia empresa (B12345674) | 400 | Coincide | 06/12/2026 | Superada |

### Documentos: listado y filtros

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| B3-10 | Listar los documentos del taller | 5 documentos | Coincide | 14/11/2026 | Superada |
| B3-11 | Filtrar por `tipo=ALBARAN` | 2 | Coincide | 14/11/2026 | Superada |
| B3-12 | Filtrar por `desde=2026-11-01` | 1 | Coincide | 14/11/2026 | Superada |
| B3-13 | Filtrar por `importeMin=500` | 2 | Coincide | 14/11/2026 | Superada |
| B3-14 | Filtrar con un valor no válido (`tipo=XYZ`) | 400 | Coincide | 14/11/2026 | Superada |
| B3-15 | Detalle de la factura F-2026-0153 | 2 albaranes vinculados | Coincide | 14/11/2026 | Superada |
| B3-16 | La frutería consulta un documento del taller | 404 | Coincide | 14/11/2026 | Superada |

### Documentos: crear, editar y permisos

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| B3-17 | El empleado crea un albarán con una línea | 201 con 1 línea | Coincide | 14/11/2026 | Superada |
| B3-18 | Subir dos veces el mismo uuid | 409 | Coincide | 14/11/2026 | Superada |
| B3-19 | Crear un documento con total negativo | 400 | Coincide | 14/11/2026 | Superada |
| B3-20 | El empleado edita su propio documento | 200 | Coincide | 14/11/2026 | Superada |
| B3-21 | El empleado edita un documento ajeno | 403 | Coincide | 14/11/2026 | Superada |
| B3-22 | El empleado cambia el estado | 403 | Coincide | 14/11/2026 | Superada |
| B3-23 | El admin cambia el estado a REVISADO | 200, estado REVISADO | Coincide | 14/11/2026 | Superada |

### Vinculación de albaranes

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| B3-24 | Vincular un tercer albarán a la factura | Suma 655, `cuadra = false` | Coincide | 14/11/2026 | Superada |
| B3-25 | Desvincularlo | `cuadra = true` | Coincide | 14/11/2026 | Superada |
| B3-26 | Vincular un albarán de otro proveedor | 409 | Coincide | 14/11/2026 | Superada |
| B3-27 | Vincular una factura como si fuera un albarán | 409 | Coincide | 14/11/2026 | Superada |
| B3-28 | El empleado vincula un albarán | 403 | Coincide | 14/11/2026 | Superada |

### Borrado lógico

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| B3-29 | El empleado borra su documento | 204 | Coincide | 14/11/2026 | Superada |
| B3-30 | Consultar el documento borrado | 404 | Coincide | 14/11/2026 | Superada |

### Gestión de usuarios

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| B3-31 | Alta con una contraseña débil | 400 | Coincide | 14/11/2026 | Superada |
| B3-32 | El admin da de alta un empleado | 201 | Coincide | 14/11/2026 | Superada |
| B3-33 | El empleado da de alta un usuario | 403 | Coincide | 14/11/2026 | Superada |
| B3-34 | El nuevo empleado inicia sesión | Devuelve un token | Coincide | 14/11/2026 | Superada |
| B3-35 | Cambiar la contraseña propia | 204 | Coincide | 14/11/2026 | Superada |
| B3-36 | El admin se desactiva a sí mismo | 409 | Coincide | 14/11/2026 | Superada |
| B3-37 | El admin desactiva al nuevo empleado | 204 | Coincide | 14/11/2026 | Superada |
| B3-38 | El usuario desactivado inicia sesión | 401 | Coincide | 14/11/2026 | Superada |

---

## Fase 2 · Bloque 4 · Ficheros y sincronización

**Cómo se ejecuta:** con el backend arrancado, desde la carpeta `backend`:
`powershell -ExecutionPolicy Bypass -File pruebas\prueba-bloque4.ps1`
Crea sus propios documentos con uuid al azar y los borra al terminar, así que se puede repetir.

**Resultado de la ejecución:** 26 OK, 0 FALLOS (06/12/2026). Evidencia: `capturas/F2-B4-ficheros-sync.png`.
Prueba de regresión: `prueba-bloque3.ps1` repetida tras el bloque 4, 40 OK, 0 FALLOS.

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| B4-01 | Login de los tres usuarios de prueba | Tres tokens | Coincide | 06/12/2026 | Superada |
| B4-02 | Preparación: el empleado crea un documento | 201 | Coincide | 06/12/2026 | Superada |
| B4-03 | Subir una página JPEG a su documento | 201, página 1 | Coincide | 06/12/2026 | Superada |
| B4-04 | Subir una segunda página PNG | 201, página 2 | Coincide | 06/12/2026 | Superada |
| B4-05 | El detalle muestra los ficheros | 2 ficheros | Coincide | 06/12/2026 | Superada |
| B4-06 | Descargar la página 1 | Mismo tamaño, image/jpeg | Coincide | 06/12/2026 | Superada |
| B4-07 | Texto con extensión .jpg | 400 (se comprueba el contenido) | Coincide | 06/12/2026 | Superada |
| B4-08 | Mezclar un PDF con páginas escaneadas | 409 | Coincide | 06/12/2026 | Superada |
| B4-09 | Fichero de más de 10 MB | 413 | Coincide | 06/12/2026 | Superada |
| B4-10 | La frutería descarga un fichero del taller | 404 | Coincide | 06/12/2026 | Superada |
| B4-11 | El empleado adjunta a un documento ajeno | 403 | Coincide | 06/12/2026 | Superada |
| B4-12 | El admin borra una página | 204 y queda 1 fichero | Coincide | 06/12/2026 | Superada |
| B4-13 | Descargar un fichero borrado | 404 | Coincide | 06/12/2026 | Superada |
| B4-14 | Subir un documento escaneado sin conexión | CREADO | Coincide | 06/12/2026 | Superada |
| B4-15 | Proveedor nuevo leído sin conexión | Dado de alta por su NIF | Coincide | 06/12/2026 | Superada |
| B4-16 | Reenviar el mismo lote | No duplica el documento | Coincide | 06/12/2026 | Superada |
| B4-17 | Cambio más reciente en el móvil | ACTUALIZADO | Coincide | 06/12/2026 | Superada |
| B4-18 | Cambio más antiguo que el del servidor | DESCARTADO (gana el servidor) | Coincide | 06/12/2026 | Superada |
| B4-19 | Lote con un documento erróneo | Se guarda el bueno; RECHAZADO el malo | Coincide | 06/12/2026 | Superada |
| B4-20 | El empleado modifica un documento ajeno por sincronización | RECHAZADO | Coincide | 06/12/2026 | Superada |
| B4-21 | Otra empresa usa un uuid ajeno | RECHAZADO | Coincide | 06/12/2026 | Superada |
| B4-22 | Primera sincronización de cambios | Todos los documentos y proveedores | Coincide | 06/12/2026 | Superada |
| B4-23 | Borrar sin conexión un documento ya subido | ELIMINADO | Coincide | 06/12/2026 | Superada |
| B4-24 | Cambios desde la última sincronización | El borrado llega en «eliminados» | Coincide | 06/12/2026 | Superada |
| B4-25 | Cambios de la frutería | Solo sus documentos | Coincide | 06/12/2026 | Superada |
| B4-26 | Fecha «desde» mal escrita | 400 | Coincide | 06/12/2026 | Superada |

### Swagger y Docker (bloque 4, partes C y D)

**Cómo se ejecuta:** a mano. Swagger: abrir `http://localhost:8080/swagger-ui.html`. Docker: ver «Despliegue con Docker» en `backend/README.md`.
Evidencias de Swagger: `capturas/F2-B4-swagger-1.png` y `capturas/F2-B4-swagger-2.png`.

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| B4-27 | Swagger UI accesible en /swagger-ui.html | Lista de endpoints agrupados por controlador | Coincide: 32 endpoints en 7 controladores y todos los esquemas | 06/12/2026 | Superada |
| B4-28 | Authorize con un token y probar GET /api/auth/me | 200 con los datos del usuario | Coincide: login 200 desde Swagger, Authorize con el token y /api/auth/me 200 con cabecera Bearer | 06/12/2026 | Superada |
| B4-29 | `docker compose --profile completo up -d --build` | MySQL y backend en marcha; /api/estado responde | Coincide: imagen construida (62 s), MySQL «healthy» y /api/estado OK con hora de España | 06/12/2026 | Superada |
| B4-30 | Los cuatro scripts contra el backend en Docker | 11, 40, 19 y 26 OK | Coincide: los cuatro scripts en verde contra el backend en Docker | 06/12/2026 | Superada |
| B4-31 | Fichero subido tras reiniciar el contenedor del backend | Se sigue descargando (volumen persistente) | Coincide: el fichero subido (300 bytes) se descarga tras `docker compose --profile completo restart backend` | 06/12/2026 | Superada |

---

## Fase 3 · Registro de clientes

**Cómo se ejecuta:** con el backend arrancado, desde la carpeta `backend`:
`powershell -ExecutionPolicy Bypass -File pruebas\prueba-registro.ps1`
Cada ejecución registra una empresa con un NIF y un correo al azar, así que se puede repetir.
Las decisiones y reglas están en `docs/fase3/registro-clientes.md`.

**Resultado de la ejecución:** 19 OK, 0 FALLOS (06/12/2026). Evidencia: `capturas/F3-registro-clientes.png`. Repetida el 07/12/2026 tras añadir el tipo de empresa, el cargo y el correo de la empresa (REG-20 a REG-24): 24 OK, 0 FALLOS. Evidencia: `capturas/F3-registro-clientes-2.png`.

### Registro correcto

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| REG-01 | Registro con todos los datos correctos | 201 con token | Coincide | 06/12/2026 | Superada |
| REG-02 | El usuario creado es ADMIN | rol = ADMIN | Coincide | 06/12/2026 | Superada |
| REG-03 | La respuesta incluye el NIF de la empresa | empresaNif = NIF enviado | Coincide | 06/12/2026 | Superada |
| REG-04 | `/auth/me` devuelve apellidos y nombre comercial | Coinciden | Coincide | 06/12/2026 | Superada |
| REG-05 | Iniciar sesión con la cuenta nueva | Token | Coincide | 06/12/2026 | Superada |
| REG-06 | El login del taller incluye su NIF | B12345674 | Coincide | 06/12/2026 | Superada |
| REG-20 | Se guardan el tipo de empresa y el cargo | `empresaFormaJuridica` = SL, `cargo` = ADMINISTRADOR_UNICO | Coincide | 07/12/2026 | Superada |
| REG-21 | Se guardan el correo de la empresa (distinto del de acceso) y el domicilio | `empresaEmail`, código postal 28001 y municipio Madrid | Coincide | 07/12/2026 | Superada |

### Reglas de negocio

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| REG-07 | Registrar otra vez el mismo NIF | 409 | Coincide | 06/12/2026 | Superada |
| REG-08 | Registrar un correo ya usado | 409 | Coincide | 06/12/2026 | Superada |
| REG-09 | NIF con dígito de control incorrecto | 400 | Coincide | 06/12/2026 | Superada |
| REG-10 | Contraseñas distintas | 400 | Coincide | 06/12/2026 | Superada |
| REG-11 | Contraseña sin números | 400 | Coincide | 06/12/2026 | Superada |
| REG-12 | Sin aceptar la política de privacidad | 400 | Coincide | 06/12/2026 | Superada |
| REG-13 | Código postal inexistente (99999) | 400 | Coincide | 06/12/2026 | Superada |
| REG-14 | Teléfono no válido | 400 | Coincide | 06/12/2026 | Superada |
| REG-15 | Falta la razón social | 400 | Coincide | 06/12/2026 | Superada |
| REG-16 | Ningún intento fallido crea la cuenta | El login falla | Coincide | 06/12/2026 | Superada |
| REG-22 | Una S.L. con un DNI en lugar de un CIF | 400 («Introduzca un número de identificador válido») | Coincide | 07/12/2026 | Superada |
| REG-23 | Un cargo que no es de una S.L. (Presidente/a, propio de una S.A.) | 400 | Coincide | 07/12/2026 | Superada |
| REG-24 | Un autónomo con su DNI y cargo Titular | Registro correcto, tipo AUTONOMO | Coincide | 07/12/2026 | Superada |

### Aislamiento de la empresa nueva

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| REG-17 | La empresa nueva lista sus documentos | 0 documentos | Coincide | 06/12/2026 | Superada |
| REG-18 | Consulta un proveedor del taller | 404 | Coincide | 06/12/2026 | Superada |
| REG-19 | Se da de alta como su propio proveedor | 400 | Coincide | 06/12/2026 | Superada |

## Fase 3 · Seguridad: límite de peticiones y usuario desactivado

Medidas contra abusos añadidas tras revisar «¿qué pasa si alguien abusa del sistema?». Están explicadas en `backend/README.md`.

- **Límite de peticiones** (algoritmo *token bucket*): login y registro, 20 por minuto por IP; subidas, 30 por minuto por usuario; resto de la API, 120 por minuto por usuario. Al superarlo, 429 con `Retry-After`.
- **Corte inmediato del usuario desactivado:** antes, un usuario desactivado podía seguir usando su token hasta 8 horas; ahora recibe 401 en la siguiente petición.
- **Registro de seguridad:** `logs/seguridad.log`, un fichero por día que se conserva 30 días, con logins, altas, 429, 403, accesos de usuarios desactivados y cambios de estado, rol y contraseña.

**Cómo se ejecuta:** con el backend arrancado, desde la carpeta `backend`, **dejando 1 minuto entre script y script** (ver INC-11) y con `prueba-limite.ps1` la última:
`powershell -ExecutionPolicy Bypass -File pruebas\prueba-desactivado.ps1`
`powershell -ExecutionPolicy Bypass -File pruebas\prueba-limite.ps1`

**Resultado de la ejecución:** 13 OK y 12 OK, 0 FALLOS (07/12/2026). Con estas medidas activas se repitieron todos los scripts anteriores (seguridad 11, bloque 3 40, registro 19, bloque 4 26): todos en verde. Evidencias: `capturas/F3-seguridad-desactivado.png` (incluye las últimas líneas de `seguridad.log`) y `capturas/F3-seguridad-limite.png`.

### Límite de peticiones (`prueba-limite.ps1`)
| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| LIM-01 | Login del admin y del empleado | 200 con token | Coincide | 07/12/2026 | Superada |
| LIM-02 | 10 consultas seguidas de un usuario normal | Ninguna se bloquea | Coincide | 07/12/2026 | Superada |
| LIM-03 | Subidas (`POST /sync/subir`) en bucle del mismo usuario | 429 antes del envío 32 (límite 30/min) | Coincide | 07/12/2026 | Superada |
| LIM-04 | Subidas anteriores al bloqueo | Todas 200 | Coincide | 07/12/2026 | Superada |
| LIM-05 | Respuesta 429 de las subidas | Cabecera `Retry-After` ≥ 1 segundo | Coincide | 07/12/2026 | Superada |
| LIM-06 | Con las subidas bloqueadas, el mismo usuario consulta (`GET /auth/me`) | 200 (cada tipo tiene su propio límite) | Coincide | 07/12/2026 | Superada |
| LIM-07 | Otro usuario de la misma empresa sube | 200 (se cuenta por usuario) | Coincide | 07/12/2026 | Superada |
| LIM-08 | Logins fallidos en bucle desde la misma IP | 429 antes del intento 22 (límite 20/min) | Coincide | 07/12/2026 | Superada |
| LIM-09 | Intentos anteriores al bloqueo | Todos 401 | Coincide | 07/12/2026 | Superada |
| LIM-10 | Cuerpo de la respuesta 429 | `DEMASIADAS_PETICIONES` y `Retry-After` | Coincide | 07/12/2026 | Superada |
| LIM-11 | Login con la contraseña correcta durante el bloqueo | 429 (el bloqueo es por IP) | Coincide | 07/12/2026 | Superada |
| LIM-12 | Login pasado el tiempo de `Retry-After` | 200: el bloqueo se levanta solo | Coincide | 07/12/2026 | Superada |

### Usuario desactivado y registro de seguridad (`prueba-desactivado.ps1`)
| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| DES-01 | Login del admin del taller | 200 con token | Coincide | 07/12/2026 | Superada |
| DES-02 | El admin crea un empleado de prueba | 201 | Coincide | 07/12/2026 | Superada |
| DES-03 | El empleado inicia sesión y usa la API | 200 | Coincide | 07/12/2026 | Superada |
| DES-04 | El admin desactiva al empleado (`DELETE /usuarios/{id}`) | 204 | Coincide | 07/12/2026 | Superada |
| DES-05 | El empleado usa su token, que aún no ha caducado | 401 `USUARIO_DESACTIVADO` al momento | Coincide | 07/12/2026 | Superada |
| DES-06 | El token desactivado en otra ruta (`GET /documentos`) | 401 | Coincide | 07/12/2026 | Superada |
| DES-07 | El empleado desactivado intenta iniciar sesión | 401 | Coincide | 07/12/2026 | Superada |
| DES-08 | El admin lo reactiva (`PUT /usuarios/{id}`) | Su token vuelve a funcionar al momento | Coincide | 07/12/2026 | Superada |
| DES-09 | Un empleado entra en la gestión de usuarios | 403 | Coincide | 07/12/2026 | Superada |
| DES-10 | `seguridad.log`: login fallido | Línea `LOGIN_FALLIDO` con el correo | Coincide | 07/12/2026 | Superada |
| DES-11 | `seguridad.log`: desactivación | Línea `USUARIO_DESACTIVADO` con quién lo hizo y a quién | Coincide | 07/12/2026 | Superada |
| DES-12 | `seguridad.log`: uso del token desactivado | Líneas `ACCESO_DESACTIVADO` con la ruta | Coincide | 07/12/2026 | Superada |
| DES-13 | `seguridad.log`: acceso sin permiso | Línea `ACCESO_DENEGADO` con `GET /api/usuarios` | Coincide | 07/12/2026 | Superada |

## Fase 3 · Administración: datos de la empresa

Pantalla «Datos de la empresa» (solo administrador). Hay dos niveles: los datos de contacto se cambian directamente, y los datos fiscales (razón social, forma jurídica y domicilio fiscal) solo con un trámite protegido. Ese trámite pide motivo, fecha «válido desde», la contraseña del administrador y una confirmación, y crea una versión nueva en la tabla `empresa_datos_fiscales`. La app compara cada factura con la versión vigente en su fecha de emisión. El NIF no se puede cambiar. Diseño en `docs/fase3/administracion.md`.

**Cómo se ejecuta:** antes, una sola vez, la migración `database/05_empresa_datos_fiscales.sql` (ver INC-14). Después, con el backend recompilado y arrancado (ver INC-13), desde la carpeta `backend` y dejando 1 minuto tras otro script (INC-11):
`powershell -ExecutionPolicy Bypass -File pruebas\prueba-empresa.ps1`
Cada ejecución registra empresas nuevas con datos al azar, así que se puede repetir y nunca modifica los datos del taller de prueba.

**Resultado de la ejecución:** 27 OK, 0 FALLOS (07/12/2026), después de corregir la lectura de los errores en el script (INC-12). Evidencia: sin captura.

**No cubierto por el script:** que un cambio con fecha futura se aplique cuando llega esa fecha, porque habría que adelantar el reloj. El script sí comprueba que, hasta entonces, siguen vigentes los datos anteriores (EMP-20 y EMP-21).

### Preparación

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| EMP-01 | Registrar una empresa S.L. de prueba y crear un empleado | Token del admin y del empleado | Coincide | 07/12/2026 | Superada |

### Consulta

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| EMP-02 | El administrador consulta su empresa (`GET /api/empresa`) | 200 con su NIF | Coincide | 07/12/2026 | Superada |
| EMP-03 | Historial de una empresa recién registrada | 1 versión con motivo «Alta de la empresa» | Coincide | 07/12/2026 | Superada |
| EMP-04 | Un empleado consulta la pantalla de empresa | 403 | Coincide | 07/12/2026 | Superada |
| EMP-05 | Un empleado pide el historial fiscal (`GET /api/empresa/datos-fiscales`) | 200 con 1 versión (la app lo necesita para comprobar facturas) | Coincide | 07/12/2026 | Superada |

### Datos de contacto

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| EMP-06 | El administrador cambia nombre comercial y teléfono (`PUT /api/empresa/contacto`) | 200 con los datos nuevos, sin trámite | Coincide | 07/12/2026 | Superada |
| EMP-07 | Teléfono no válido | 400 en `telefono` | Coincide | 07/12/2026 | Superada |
| EMP-08 | Un empleado cambia el contacto | 403 | Coincide | 07/12/2026 | Superada |

### Trámite protegido: reglas

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| EMP-09 | Un empleado cambia los datos fiscales | 403 | Coincide | 07/12/2026 | Superada |
| EMP-10 | Contraseña del administrador incorrecta | 400 en `password` y línea `CAMBIO_FISCAL_FALLO` en `seguridad.log` | Coincide | 07/12/2026 | Superada |
| EMP-11 | Sin motivo | 400 en `motivo` | Coincide | 07/12/2026 | Superada |
| EMP-12 | Sin confirmar que se ha comprobado la documentación | 400 en `confirmaDocumentacion` | Coincide | 07/12/2026 | Superada |
| EMP-13 | «Válido desde» igual a la fecha del alta | 400 en `validoDesde` (no se reescribe el pasado) | Coincide | 07/12/2026 | Superada |
| EMP-14 | «Válido desde» a más de un año vista | 400 en `validoDesde` | Coincide | 07/12/2026 | Superada |
| EMP-15 | Datos iguales a los vigentes | 400 en `datos` | Coincide | 07/12/2026 | Superada |
| EMP-16 | Código postal inexistente (99999) | 400 en `codigoPostal` | Coincide | 07/12/2026 | Superada |
| EMP-17 | Ningún intento fallido crea una versión | El historial sigue con 1 versión | Coincide | 07/12/2026 | Superada |

### Trámite protegido: cambios correctos

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| EMP-18 | Traslado con «válido desde» dentro de 30 días | 201 y versión 2 con el CP 28108 | Coincide | 07/12/2026 | Superada |
| EMP-19 | Queda registrado quién hizo el cambio y por qué | Versión 2 con el usuario y el motivo | Coincide | 07/12/2026 | Superada |
| EMP-20 | Datos vigentes antes de que llegue la fecha | La empresa sigue con el CP 28001 | Coincide | 07/12/2026 | Superada |
| EMP-21 | `/auth/me` antes de que llegue la fecha | Sigue con el CP 28001 | Coincide | 07/12/2026 | Superada |
| EMP-22 | Cambio con fecha anterior al último registrado | 400 en `validoDesde` | Coincide | 07/12/2026 | Superada |
| EMP-23 | Transformación de S.L. en S.A. | 201 con forma jurídica SA | Coincide | 07/12/2026 | Superada |
| EMP-24 | El NIF tras la transformación | Igual que antes (no se puede cambiar) | Coincide | 07/12/2026 | Superada |
| EMP-25 | El empleado pide el historial tras los cambios | 3 versiones, la más reciente primero | Coincide | 07/12/2026 | Superada |

### Autónomo

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| EMP-26 | Un autónomo intenta pasar a S.L. | 400 en `formaJuridica` (cambia el NIF: es otra empresa) | Coincide | 07/12/2026 | Superada |
| EMP-27 | Un autónomo traslada su domicilio fiscal | 201 y versión 2 | Coincide | 07/12/2026 | Superada |

## Fase 3 · App Android (pruebas manuales)

**Cómo se ejecuta:** a mano en el emulador o en una tablet, con MySQL (Docker) y el backend arrancados y
`android\adb-reverse.bat` ejecutado. En Android Studio, configuración **app** y botón **Run**.
Usuarios de prueba: ver `backend/README.md`.
**Evidencias:** una captura del emulador por prueba superada, con el formato `F3-A<bloque>-<descripción>.png`
(por ejemplo, `F3-A1-listado-tablet.png`).

**Evidencias (06/12/2026, emuladores Pixel 7 y Pixel Tablet):**

| Captura | Qué muestra | Pruebas |
| --- | --- | --- |
| `capturas/F3-A1-login.png` | Pantalla de inicio de sesión | APP-01 |
| `capturas/F3-A1-listado-documentos.png` | Listado con el filtro «Todos» (5 documentos del taller, con tildes) | APP-01, APP-02 |
| `capturas/F3-A1-filtro-facturas.png` | Filtro «Facturas» (3 documentos) | APP-05 |
| `capturas/F3-A1-tablet-horizontal.png` | Tablet en horizontal: lista a la izquierda y detalle del albarán A-8902 a la derecha, con la tabla de líneas completa | APP-08 |
| `capturas/F3-A1-tablet-vertical.png` | Tablet en vertical: dos columnas; el detalle usa su diseño compacto | APP-08 |
| `capturas/F3-A1-movil-horizontal.png` | Móvil en horizontal: se aplica el diseño de dos columnas (lista y detalle) y la lista queda apretada. El botón redondo «☰» es del sistema del móvil, no de la app | APP-09, MEJ-02 |
| `capturas/F3-A3-menu-escanear-filtro-pendientes.png` | Menú «Escanear» (Escanear documento / Subir PDF) y filtro «Pendientes» | APP-05, APP-17 |
| `capturas/F3-A2-detalle-documento.png` | Detalle de NE-00321 con su selector de estado (admin) | APP-13, APP-14 |
| `capturas/F3-A2-confirmar-estado.png` | Diálogo «Cambiar estado» (Pendiente → Revisado) | APP-14 |
| `capturas/F3-A3-revision-pdf-1.png` | Revisión de la factura ficticia: documento, tipo y proveedor «✓ Recambios Norte S.A.» | APP-17, APP-19 |
| `capturas/F3-A3-revision-pdf-2.png` | Revisión: número, fecha e importes leídos (379,20 + 79,63 = 458,83) | APP-17 |
| `capturas/F3-A3-descartar-documento.png` | Diálogo «Descartar documento» | APP-22 |
| `capturas/F3-A3-guardado-pendiente.png` | Tablet: factura RN-2026-0412 recién guardada, con «Sin enviar», el aviso «1 documento… pendiente de enviar» y su detalle sin selector de estado | APP-23, APP-24 |
| `capturas/F3-A3-Uso-SinConexion.png` | Con el backend detenido: aviso «No se ha podido actualizar…» y la lista, los filtros y el detalle siguen funcionando | APP-25, APP-26 |
| `capturas/F3-A3-Envio-SinConexion.png` | Documentos guardados sin conexión: el contador de pendientes aumenta | APP-27 |
| `capturas/F3-app-registro-1.png` | Tablet: formulario de registro en dos columnas («1. Responsable de la empresa» y «2. Datos de la empresa») | APP-30 |
| `capturas/F3-app-cliente-ok.png` | Revisión de la factura ficticia como el taller: «Cliente de la factura» con ✓ NIF B12345674 y ✓ domicilio 28013 Madrid; proveedor A11111119 «Recambios Norte S.A.» | APP-32 |
| `capturas/F3-app-cliente-aviso.png` | Revisión como la frutería: «Cliente de la factura» con ⚠ NIF 12345678Z y ⚠ domicilio 28901 Getafe | APP-33 |
| `capturas/F3-app-cliente-aviso-2.png` | Diálogo «Comprueba el documento» al pulsar Guardar con avisos | APP-33 |
| APP-33 | Subir la misma factura como la frutería (12345678Z, 28901 Getafe) | Dos ⚠ (NIF y domicilio no aparecen); al guardar, diálogo «Comprueba el documento» con los avisos y «Revisar» / «Guardar igualmente» | Coincide | 07/12/2026 | Superada |

### Bloque A1 · Inicio de sesión y listado

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| APP-01 | Iniciar sesión con admin@tallergotera.es | Se abre el listado con los 5 documentos del taller | Coincide | 05/12/2026 | Superada |
| APP-02 | Nombres con tildes en el listado (tras INC-07) | «Neumáticos Express S.L.», «Lubricantes Ibéricos S.L.» | Coincide | 05/12/2026 | Superada |
| APP-03 | Iniciar sesión con un correo no registrado | Mensaje de credenciales incorrectas | Coincide | 06/12/2026 | Superada |
| APP-04 | Iniciar sesión con contraseña incorrecta | Mensaje de credenciales incorrectas | Coincide | 06/12/2026 | Superada |
| APP-05 | Filtros Facturas, Albaranes y Pendientes | La lista muestra solo los documentos de ese filtro | Coincide | 06/12/2026 | Superada |
| APP-06 | Buscar por número de documento | La lista se reduce a las coincidencias | Coincide | 06/12/2026 | Superada |
| APP-07 | Cerrar sesión con el icono de salida | Vuelve a la pantalla de inicio de sesión | Coincide | 06/12/2026 | Superada |
| APP-08 | Diseño en tablet | Lista a la izquierda y detalle a la derecha | Coincide en horizontal y en vertical (Pixel Tablet). En vertical el panel de detalle pasa a su diseño compacto (líneas en dos renglones) | 06/12/2026 | Superada |
| APP-09 | Diseño en móvil | Filtros desplazables en horizontal; nada cortado | Coincide. En horizontal se aplica el diseño de tablet y la lista queda apretada (MEJ-02) | 06/12/2026 | Superada |
| APP-10 | Backend detenido | Mensaje «No se puede conectar con el servidor» y botón Reintentar | Coincide | 06/12/2026 | Superada |

### Bloque A2 · Detalle del documento y cambio de estado

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| APP-11 | Abrir la factura F-2026-0153 | Líneas, importes (total 605,00 €) y albaranes vinculados | Coincide | 06/12/2026 | Superada |
| APP-12 | Abrir el albarán A-8841 | Indica que está incluido en la factura F-2026-0153 | Coincide | 06/12/2026 | Superada |
| APP-13 | Admin cambia NE-00321 a Pagado y pulsa Cancelar | El estado no cambia | Coincide | 06/12/2026 | Superada |
| APP-14 | Admin cambia NE-00321 a Pagado y pulsa Confirmar | Cambia en el detalle y en el listado | Coincide | 06/12/2026 | Superada |
| APP-15 | Abrir un documento como empleado | No aparece el selector de estado | Coincide | 06/12/2026 | Superada |
| APP-16 | Móvil: flecha y botón «atrás» en el detalle | Vuelven al listado sin cerrar la app | Coincide | 06/12/2026 | Superada |

### Bloque A3.1 · Escáner, OCR y revisión

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| APP-17 | Subir una factura en PDF | El OCR lee las etiquetas y rellena el formulario de revisión | Coincide | 06/12/2026 | Superada |
| APP-18 | Escanear con la cámara o importar de la galería | Se abre la revisión con los datos leídos (requiere Google Play en el emulador) | Coincide | 06/12/2026 | Superada |
| APP-19 | NIF de un proveedor existente y de uno desconocido | «✓ nombre del proveedor» y «Proveedor nuevo», respectivamente | Coincide: con A11111119 sale «✓ Recambios Norte S.A.» (y la ficha del NIF del cliente, B12345674); con un NIF desconocido sale «Proveedor nuevo» y el campo de nombre | 06/12/2026 | Superada |
| APP-20 | Guardar con la fecha vacía o un total no numérico | Los campos se marcan en rojo con su mensaje | Coincide | 06/12/2026 | Superada |
| APP-21 | Cambiar un importe para que base + IVA no sume el total | Aviso «Base + IVA no coincide con el total» (no bloquea) | Coincide | 06/12/2026 | Superada |
| APP-22 | Pulsar la X o «atrás» durante la revisión | Pide confirmación antes de descartar | Coincide | 06/12/2026 | Superada |

### Bloque A3.2a · Copia local y modo sin conexión

Diseño en `docs/fase3/modo-sin-conexion.md`. En esta parte los documentos se guardan en el dispositivo; el envío automático al servidor es la parte A3.2b.

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| APP-23 | Revisar la factura ficticia y pulsar «Guardar» | Vuelve al listado con el aviso «Documento guardado en el dispositivo…»; la factura aparece la primera con «Sin enviar» y el contador «1 documento… pendiente de enviar» | Coincide | 07/12/2026 | Superada |
| APP-24 | Abrir el documento recién guardado (admin) | Aviso «Guardado en este dispositivo · pendiente de enviar», «PDF adjunto» y sin selector de estado | Coincide | 07/12/2026 | Superada |
| APP-25 | Detener el backend y pulsar ⟳ | Aviso «No se ha podido actualizar… Se muestran los datos guardados en el dispositivo»; la lista sigue visible | Coincide | 07/12/2026 | Superada |
| APP-26 | Sin conexión: filtros, búsqueda por proveedor y detalle de otra factura | Todo funciona con la copia local | Coincide | 07/12/2026 | Superada |
| APP-27 | Sin conexión: escanear y guardar otro documento | Se guarda igual y el contador de pendientes aumenta (se guardaron 2 más: 3 pendientes) | Coincide | 07/12/2026 | Superada |
| APP-28 | Pulsar «Salir» con documentos sin enviar | Pide confirmación («se borrarán») antes de cerrar sesión | Coincide | 07/12/2026 | Superada |
| APP-29 | Cancelar el cierre de sesión | La sesión sigue abierta y los pendientes se conservan | Coincide | 07/12/2026 | Superada |

### Bloque A3.2b · Envío al servidor, documentos rechazados y documento original

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| APP-34 | Abrir la app con el backend arrancado y 3 documentos sin enviar | Se envían solos (datos y PDF); desaparece «Sin enviar» y los ficheros llegan a `backend/uploads/` | Coincide: 2 enviados y 1 rechazado (APP-35) | 07/12/2026 | Superada |
| APP-35 | Documento guardado sin conexión con el NIF de la propia empresa como proveedor | El servidor lo rechaza: «Error al enviar» y en el detalle «No se ha podido enviar al servidor» con el motivo (regla del NIF del cliente) | Coincide | 07/12/2026 | Superada |
| APP-36 | Modo avión: guardar un documento | Aviso «Sin conexión»; el documento queda «Sin enviar» | Coincide | 07/12/2026 | Superada |
| APP-37 | Quitar el modo avión sin tocar la app | WorkManager envía el documento solo | Coincide | 07/12/2026 | Superada |
| APP-38 | Abrir el detalle de un documento con PDF | Tarjeta «Documento original» con la factura a todo el ancho; se sigue viendo en modo avión | Coincide | 07/12/2026 | Superada |
| APP-39 | Documento en «Error al enviar» (provocado con el Database Inspector): «Corregir y reenviar» | Se abre «Corregir documento» con sus datos y su PDF sin repetir el OCR; al guardar vuelve a «Sin enviar» y se envía al recuperar la conexión | Coincide | 07/12/2026 | Superada |
| APP-40 | «Descartar» y después «Cancelar» | No se borra nada | Coincide | 07/12/2026 | Superada |
| APP-41 | «Descartar» y confirmar | El documento desaparece de la lista con sus ficheros; aviso «Documento descartado» | Coincide | 07/12/2026 | Superada |

### Registro de clientes y cliente de la factura

Diseño en `docs/fase3/registro-clientes.md` y `docs/fase3/municipios.md`.

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| APP-30 | Abrir «¿No tienes cuenta? Regístrate» en tablet | Formulario en dos columnas: «Responsable de la empresa» (tipo de empresa, cargo, nombre, apellidos, correo y contraseña) y «Datos de la empresa» | Coincide | 07/12/2026 | Superada |
| APP-31 | Registrar una empresa desde la app | Identificador no válido para el tipo: «Introduzca un número de identificador válido»; el municipio sugiere de la lista del INE y rellena la provincia; «Es el mismo correo de registro» copia el correo; al crear la cuenta entra directamente | Coincide | 07/12/2026 | Superada |
| APP-32 | Subir la factura ficticia como el taller (B12345674, 28013 Madrid) | «Cliente de la factura» con ✓ NIF y ✓ domicilio fiscal; el NIF del taller no se propone como proveedor (se propone A11111119) | Coincide | 07/12/2026 | Superada |

### Observaciones y mejoras detectadas en las pruebas

| Id | Fecha | Prueba | Observación | Propuesta | Estado |
| --- | --- | --- | --- | --- | --- |
| MEJ-01 | 06/12/2026 | APP-19 | En la tarjeta «Proveedor» de la revisión solo se ven el NIF y el nombre del proveedor; falta la información relevante (ver `capturas/F3-A3-revision-pdf-1.png`) | Mostrar nombre, dirección, teléfono y correo del proveedor encontrado; si es nuevo, los datos leídos por el OCR para darlo de alta | Pendiente de valorar |
| MEJ-02 | 06/12/2026 | APP-09 | Con el móvil en horizontal (`capturas/F3-A1-movil-horizontal.png`) el ancho supera 700 dp y se usa el diseño de tablet; la cabecera, el buscador y los filtros ocupan más de la mitad de la altura y solo se ve un documento y medio | Usar dos columnas solo con ancho **y** alto suficientes (window size classes de Android) o compactar la cabecera en pantallas bajas | Pendiente de valorar |

---

## Incidencias

Problemas encontrados durante las pruebas y cómo se resolvieron.

| Id | Fecha | Fase | Problema | Causa | Solución |
| --- | --- | --- | --- | --- | --- |
| INC-01 | 02/11/2026 | 1 | Docker Desktop no arrancaba: «WSL is not installed» | La característica «Subsistema de Windows para Linux» estaba desactivada | Activar «Subsistema de Windows para Linux» y «Plataforma de máquina virtual», actualizar WSL y reiniciar |
| INC-02 | 02/11/2026 | 1 | `docker compose up` daba «no configuration file provided» | La terminal no estaba en la carpeta de `docker-compose.yml` | Abrir la terminal en la carpeta del proyecto («Abrir en Terminal») |
| INC-03 | 02/11/2026 | 1 | «Volume is in use» al recrear la base de datos tras el cambio de nombre | El contenedor antiguo seguía usando el volumen | Borrar el contenedor y el volumen con `docker rm -f` y `docker volume rm` |
| INC-04 | 14/11/2026 | 2 · B2 | Fallaba la prueba B2-09 aunque el backend era correcto | Windows PowerShell 5.1 decodifica mal las tildes del JSON y el script comparaba el nombre de la empresa | La prueba compara el `empresaId` (un número) en lugar del nombre |
| INC-05 | 14/11/2026 | 2 · B3 | Error de compilación «cannot find symbol» | `PropertyReferenceException` cambió de paquete en Spring Data 4 | Se reconoce la excepción por su nombre en el manejador global de errores |
| INC-06 | 05/12/2026 | 3 · A1 | La app no conectaba con el backend: *timeout* a `10.0.2.2:8080` | La red virtual del emulador no llegaba al puerto 8080 del PC (muy probablemente lo bloqueaba el Firewall de Windows) | Túnel de ADB: `adb reverse tcp:8080 tcp:8080` (script `android/adb-reverse.bat`) y `API_URL = http://localhost:8080/` en desarrollo. **Actualización 08/12/2026:** con el backend en Docker, `10.0.2.2:8080` sí responde desde el emulador (comprobado abriendo Swagger en su navegador). Se vuelve a `API_URL = http://10.0.2.2:8080/` y se elimina el script, para que la instalación no necesite `adb reverse` |
| INC-07 | 05/12/2026 | 3 · A1 | Tildes mal en la app («NeumÃ¡ticos») | El cliente MySQL que ejecuta los scripts al crear el contenedor usa latin1 por defecto, y los datos de prueba se guardaron mal codificados. Probable causa real de INC-04 | `SET NAMES utf8mb4;` al principio de `01_schema.sql` y `02_datos_prueba.sql`, y recrear la base de datos (`docker compose down -v` + `up -d`) |
| INC-08 | 06/12/2026 | 3 · Registro | El OCR descartaba los NIF de los datos de prueba (B12345678, A11111111…) | Se habían inventado sin calcular la letra o el dígito de control, y el OCR y el registro comprueban ese control | NIF de prueba corregidos en `02_datos_prueba.sql` (B12345674, A11111119, B22222228, B33333337, B44444446) y en `DatosIniciales`; los scripts generan CIF válidos con `NuevoCif` |
| INC-09 | 06/12/2026 | 3 · App | La app se quedaba en el logo al arrancar y el Logcat no mostraba el proceso | El emulador anterior estaba colgado y el equipo iba justo de memoria (Android Studio, emulador, IntelliJ, Docker y Chrome a la vez) | Se borró el emulador, se liberó memoria (70 % de uso) y se creó uno nuevo: Pixel 7 con imagen «Google Play» (API 34/35) |


| INC-10 | 06/12/2026 | 2 · B4 | Al repetir las pruebas sin recrear la base de datos fallaban «el admin solo ve usuarios de su empresa (2)» y los recuentos de documentos del bloque 3 | Las pruebas contaban un número exacto de registros: `prueba-bloque3.ps1` deja un empleado desactivado (los usuarios no se borran) y un documento de prueba de la B4-31 seguía activo. No era un fallo de seguridad: «de otra empresa: 0» | La prueba de seguridad comprueba ahora «al menos 2 y ninguno de otra empresa». Los recuentos del bloque 3 se basan en los datos de prueba iniciales: se ejecutan con la base de datos recién creada o sin documentos de prueba activos |

| INC-11 | 07/12/2026 | 3 · Seguridad | Al lanzar los scripts de prueba uno detrás de otro, `prueba-bloque4.ps1` no podía iniciar sesión (2 OK, 19 FALLOS) | No era un error: entre todos los scripts hacían más de 20 logins y registros en unos 5 segundos desde la misma IP y el nuevo límite de peticiones respondió 429, como haría ante un ataque. `seguridad.log` lo muestra con varias líneas `LIMITE_SUPERADO publica:ip:...` | Ejecutar los scripts de uno en uno, dejando 1 minuto entre ellos (el límite se recupera a 1 intento cada 3 segundos) y `prueba-limite.ps1` el último. Con eso, todos en verde |
| INC-12 | 07/12/2026 | 3 · Administración | `prueba-empresa.ps1` daba 17 OK y 10 FALLOS aunque el backend respondía bien: fallaban justo las comprobaciones que leen qué campo señala el error 400 (contraseña incorrecta, sin motivo, fecha no válida…). `seguridad.log` confirmaba que el backend había rechazado los intentos (`CAMBIO_FISCAL_FALLO`) y no se había creado ninguna versión | Windows PowerShell 5.1 no rellena `ErrorDetails` con el cuerpo de estas respuestas 400 (las genera Spring desde el controlador). Se comprobó con una llamada manual: `Status: 400` y `Cuerpo:` vacío. En `prueba-limite.ps1` y `prueba-desactivado.ps1` sí funcionaba porque esas respuestas (429 y 401) las escriben directamente los filtros de seguridad | La función `Llamar` de `prueba-empresa.ps1` lee el cuerpo directamente de la respuesta (`GetResponseStream()`) y solo usa `ErrorDetails` si no lo consigue. Con eso, 27 OK, 0 FALLOS |
| INC-13 | 07/12/2026 | 3 · Administración | Primera ejecución de `prueba-empresa.ps1`: 3 OK, 22 FALLOS. Todas las llamadas a `/api/empresa` fallaban, incluso la del empleado que debía recibir 403 | El backend en marcha era la versión anterior: en `target/classes` no estaban `EmpresaController` ni `EmpresaService`, así que la ruta no existía (404) | Parar el backend en IntelliJ, *Build → Rebuild Project* y volver a arrancarlo |
| INC-14 | 07/12/2026 | 3 · Administración | Tras recompilar, fallaba hasta la preparación: el registro de la empresa de prueba no se completaba y en `seguridad.log` no aparecía `ALTA_EMPRESA` | No se había ejecutado la migración `05_empresa_datos_fiscales.sql`. El registro guarda ahora la versión 1 del historial fiscal y, al no existir la tabla, se deshacía todo el alta. Al primer intento solo se lanzó `Get-Content` (el comando se cortó al pegarlo) y se imprimió el archivo en lugar de ejecutarlo | Ejecutar la migración con el comando completo (`Get-Content … \| docker exec -i tufactuscan-mysql mysql …`) y comprobarlo con `SHOW TABLES LIKE 'empresa_datos_fiscales'`. Las migraciones se ejecutan antes de arrancar el backend nuevo |
