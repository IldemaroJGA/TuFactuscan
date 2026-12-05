# Registro de pruebas de TuFactuScan

| Dato | Valor |
| --- | --- |
| Proyecto | TuFactuScan, Proyecto Final DAM |
| Autor | Ildemaro Gotera |
| Última actualización | 14/11/2026 |

## Resumen

| Fase y bloque | Qué se prueba | Pruebas | Superadas | Estado |
| --- | --- | --- | --- | --- |
| Fase 1 | Base de datos MySQL | 6 | 6 | Superada |
| Fase 2 · Bloque 1 | Arranque del backend y conexión a la base de datos | 3 | 3 | Superada |
| Fase 2 · Bloque 2 | Seguridad: login, JWT, roles y aislamiento | 11 | 11 | Superada |
| **Total** | | **58** | **58** | **Superadas** |
| Fase 2 · Bloque 3 | Endpoints: proveedores, documentos, vinculación y usuarios | 38 | 38 | Superada |

## Entorno de pruebas

| Elemento | Versión o valor |
| --- | --- |
| Sistema operativo | Windows con WSL 2 |
| Docker Desktop | Con contenedor `tufactuscan-mysql` (imagen `mysql:8.4`) |
| JDK | 26 (el proyecto compila para Java 21) |
| Spring Boot | 4.1.1 |
| IDE | IntelliJ IDEA Community |
| Cliente de pruebas | Windows PowerShell (`Invoke-RestMethod`) |
| Datos | `database/02_datos_prueba.sql` y usuarios creados al arrancar (ver `backend/README.md`) |

---

## Fase 1 · Base de datos

**Cómo se ejecuta:** `Get-Content database\03_consultas_validacion.sql | docker exec -i tufactuscan-mysql mysql -uroot -proot_dev_2026 -t`

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| BD-01 | Crear el esquema con `01_schema.sql` | 6 tablas creadas sin errores | 6 tablas | 02/11/2026 | Superada |
| BD-02 | Una factura cuadra con sus albaranes | F-2026-0153: total 605,00, 2 albaranes, `cuadra = 1` | Coincide | 02/11/2026 | Superada |
| BD-03 | Gasto por proveedor y mes | 605,00 · 145,81 · 774,40 | Coincide | 02/11/2026 | Superada |
| BD-04 | Vincular una factura a otra factura | Error `ck_documento_factura` | Error 3819 | 02/11/2026 | Superada |
| BD-05 | Guardar un importe negativo | Error `ck_documento_importes` | Error 3819 | 02/11/2026 | Superada |
| BD-06 | Repetir el NIF de un proveedor en la misma empresa | Error de clave duplicada | Error 1062 | 02/11/2026 | Superada |

---

## Fase 2 · Bloque 1 · Arranque del backend

**Cómo se ejecuta:** ejecutar `TuFactuScanApplication` en IntelliJ y abrir `http://localhost:8080/api/estado`.

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| B1-01 | El backend arranca y se conecta a MySQL | `Started TuFactuScanApplication` en la consola | Coincide | 14/11/2026 | Superada |
| B1-02 | Se crean los usuarios de prueba con BCrypt | 3 líneas «Usuario de prueba creado» | Coincide | 14/11/2026 | Superada |
| B1-03 | `GET /api/estado` devuelve los totales | `OK`, empresas 2, usuarios 3, proveedores 4, documentos 6 | Coincide | 14/11/2026 | Superada |

---

## Fase 2 · Bloque 2 · Seguridad

**Cómo se ejecuta:** `powershell -ExecutionPolicy Bypass -File pruebas\prueba-seguridad.ps1`, desde `backend`.

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| B2-01 | `GET /api/estado` sin token | 200 (ruta pública) | 200 | 14/11/2026 | Superada |
| B2-02 | `GET /api/auth/me` sin token | 401 | 401 | 14/11/2026 | Superada |
| B2-03 | Login con contraseña incorrecta | 401 | 401 | 14/11/2026 | Superada |
| B2-04 | Login con email mal formado | 400 | 400 | 14/11/2026 | Superada |
| B2-05 | Login del administrador | Devuelve un token JWT | Coincide | 14/11/2026 | Superada |
| B2-06 | `GET /api/auth/me` con token | 200 con los datos del admin | Coincide | 14/11/2026 | Superada |
| B2-07 | El ADMIN lista los usuarios | 200 | 200 | 14/11/2026 | Superada |
| B2-08 | El EMPLEADO lista los usuarios | 403 | 403 | 14/11/2026 | Superada |
| B2-09 | Aislamiento: el admin del taller solo ve su empresa | 2 usuarios, todos de su empresa | Coincide | 14/11/2026 | Superada |
| B2-10 | Aislamiento: la admin de la frutería solo ve su empresa | 1 usuario | Coincide | 14/11/2026 | Superada |
| B2-11 | Token con la firma manipulada | 401 | 401 | 14/11/2026 | Superada |

---

## Fase 2 · Bloque 3 · Endpoints

**Cómo se ejecuta:** `powershell -ExecutionPolicy Bypass -File pruebas\prueba-bloque3.ps1`, desde `backend`.

**Resultado de la ejecución:** 38 OK, 0 FALLOS (14/11/2026). Evidencia: `capturas/F2-B3-prueba-endpoints.png`.

### Proveedores

| Id | Prueba | Resultado esperado | Resultado obtenido | Fecha | Estado |
| --- | --- | --- | --- | --- | --- |
| B3-01 | Login de los tres usuarios de prueba | Tres tokens | Coincide | 14/11/2026 | Superada |
| B3-02 | Listar los proveedores del taller | 3 proveedores | Coincide | 14/11/2026 | Superada |
| B3-03 | Buscar un proveedor por NIF (A11111111) | Recambios Norte (id 1) | Coincide | 14/11/2026 | Superada |
| B3-04 | Crear un proveedor con un NIF repetido | 409 | Coincide | 14/11/2026 | Superada |
| B3-05 | Crear un proveedor con un NIF mal formado | 400 | Coincide | 14/11/2026 | Superada |
| B3-06 | El empleado crea un proveedor | 201 | Coincide | 14/11/2026 | Superada |
| B3-07 | El empleado borra un proveedor | 403 | Coincide | 14/11/2026 | Superada |
| B3-08 | El admin borra un proveedor | 204 | Coincide | 14/11/2026 | Superada |
| B3-09 | La frutería consulta un proveedor del taller | 404 | Coincide | 14/11/2026 | Superada |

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

## Incidencias

Problemas encontrados durante las pruebas y cómo se resolvieron.

| Id | Fecha | Fase | Problema | Causa | Solución |
| --- | --- | --- | --- | --- | --- |
| INC-01 | 02/11/2026 | 1 | Docker Desktop no arrancaba: «WSL is not installed» | La característica «Subsistema de Windows para Linux» estaba desactivada | Activar «Subsistema de Windows para Linux» y «Plataforma de máquina virtual», actualizar WSL y reiniciar |
| INC-02 | 02/11/2026 | 1 | `docker compose up` daba «no configuration file provided» | La terminal no estaba en la carpeta de `docker-compose.yml` | Abrir la terminal en la carpeta del proyecto («Abrir en Terminal») |
| INC-03 | 02/11/2026 | 1 | «Volume is in use» al recrear la base de datos tras el cambio de nombre | El contenedor antiguo seguía usando el volumen | Borrar el contenedor y el volumen con `docker rm -f` y `docker volume rm` |
| INC-04 | 14/11/2026 | 2 · B2 | Fallaba la prueba B2-09 aunque el backend era correcto | Windows PowerShell 5.1 decodifica mal las tildes del JSON y el script comparaba el nombre de la empresa | La prueba compara el `empresaId` (un número) en lugar del nombre |
| INC-05 | 14/11/2026 | 2 · B3 | Error de compilación «cannot find symbol» | `PropertyReferenceException` cambió de paquete en Spring Data 4 | Se reconoce la excepción por su nombre en el manejador global de errores |
| INC-06 | 05/12/2026 | 3 · A1 | La app no conectaba con el backend: *timeout* a `10.0.2.2:8080` | La red virtual del emulador no llegaba al puerto 8080 del PC (muy probablemente lo bloqueaba el Firewall de Windows) | Túnel de ADB: `adb reverse tcp:8080 tcp:8080` (script `android/adb-reverse.bat`) y `API_URL = http://localhost:8080/` en desarrollo |
| INC-07 | 05/12/2026 | 3 · A1 | Tildes mal en la app («NeumÃ¡ticos») | El cliente MySQL que ejecuta los scripts al crear el contenedor usa latin1 por defecto, y los datos de prueba se guardaron mal codificados. Probable causa real de INC-04 | `SET NAMES utf8mb4;` al principio de `01_schema.sql` y `02_datos_prueba.sql`, y recrear la base de datos (`docker compose down -v` + `up -d`) |
