# Fase 1 · Diseño de la API REST

La API tiene 33 endpoints bajo `/api`, agrupados en 9 recursos. Todos, salvo el login, exigen el token JWT en la cabecera `Authorization: Bearer <token>`, y todos trabajan solo con los datos de la empresa del usuario autenticado.

## Convenciones

- Formato JSON en peticiones y respuestas; fechas en ISO 8601 (`2026-11-02`, `2026-11-02T18:30:00Z`); importes como número con 2 decimales.
- Listados paginados con `?page=0&size=20&sort=fechaEmision,desc`. La respuesta incluye `content`, `totalElements` y `totalPages`.
- Errores con un cuerpo común: `{ "status": 400, "error": "VALIDACION", "mensaje": "El total no puede ser negativo", "campos": { "total": "debe ser >= 0" } }`.

| Código | Cuándo |
| --- | --- |
| 200 / 201 / 204 | Correcto / creado / sin contenido (borrados) |
| 400 | Datos no válidos |
| 401 | Sin token, token caducado o usuario desactivado (`USUARIO_DESACTIVADO`: el corte es inmediato aunque el token no haya caducado) |
| 403 | El rol no permite la operación |
| 404 | No existe o es de otra empresa (no se revela cuál de las dos) |
| 409 | Conflicto: NIF duplicado, vínculo no permitido |
| 429 | Límite de peticiones superado (cabecera `Retry-After` con los segundos de espera) |

**Límite de peticiones (contra abusos).** Login y registro: 20 por minuto por dirección IP. Sincronización y subida de ficheros: 30 por minuto por usuario. Resto de la API: 120 por minuto por usuario. Se configuran con variables de entorno (ver `backend/README.md`).

## Documentación interactiva

La API se documenta sola con **OpenAPI 3** (springdoc-openapi): con el backend arrancado, `http://localhost:8080/swagger-ui.html` muestra todos los endpoints, sus datos y sus respuestas, y permite probarlos con el botón «Authorize» y un token JWT. La definición en JSON está en `/v3/api-docs`.

## Endpoints

Rol: **Todos** = administrador y empleado; **Admin** = solo administrador; **Propio** = el empleado solo sobre lo que creó él.

### Autenticación

| Método | Ruta | Rol | Descripción |
| --- | --- | --- | --- |
| POST | `/api/auth/registro` | Público | Alta de un cliente: crea su empresa y su usuario ADMIN y devuelve lo mismo que el login (201). Campos y reglas en `docs/fase3/registro-clientes.md` |
| POST | `/api/auth/login` | Público | Recibe `email` y `password`; devuelve `token`, caducidad y datos del usuario |
| GET | `/api/auth/me` | Todos | Datos del usuario y de su empresa (incluye `empresaNif`, que la app usa en el OCR) |

El registro recibe además `formaJuridica` (`AUTONOMO`, `SL` o `SA`), `cargo` y `emailEmpresa`. Errores del registro: **400** si un dato no es válido (el campo va en `campos`, p. ej. `{"nif": "Introduzca un número de identificador válido"}` si el identificador no es válido o no corresponde al tipo de empresa, o `{"cargo": ...}` si el cargo no es de ese tipo) y **409** si el NIF o el correo ya están registrados. `GET /api/auth/me` devuelve también `cargo`, `empresaFormaJuridica`, `empresaEmail`, `empresaCodigoPostal` y `empresaMunicipio`.

### Usuarios

| Método | Ruta | Rol | Descripción |
| --- | --- | --- | --- |
| GET | `/api/usuarios` | Admin | Lista los usuarios de la empresa |
| POST | `/api/usuarios` | Admin | Crea un empleado con contraseña inicial |
| PUT | `/api/usuarios/{id}` | Admin | Edita nombre, rol o estado activo |
| PUT | `/api/usuarios/me/password` | Todos | Cambia la contraseña propia |
| DELETE | `/api/usuarios/{id}` | Admin | Desactiva el usuario (no lo borra) |

### Empresa

| Método | Ruta | Rol | Descripción |
| --- | --- | --- | --- |
| GET | `/api/empresa` | Admin | Datos vigentes, contacto e historial fiscal de la empresa |
| PUT | `/api/empresa/contacto` | Admin | Cambia nombre comercial, correo y teléfono (sin trámite) |
| POST | `/api/empresa/datos-fiscales` | Admin | Trámite protegido: crea una versión nueva de razón social, forma jurídica y domicilio fiscal (201) |
| GET | `/api/empresa/datos-fiscales` | Todos | Historial fiscal, de la versión más reciente a la más antigua (la app lo usa para comprobar cada factura con los datos vigentes en su fecha) |

El cambio de datos fiscales recibe `razonSocial`, `formaJuridica`, `direccion`, `codigoPostal`, `municipio`, `provincia`, `validoDesde` (fecha `AAAA-MM-DD`), `motivo`, `password` (la del administrador) y `confirmaDocumentacion: true`. Errores **400** con el campo en `campos`: `password` si la contraseña no es correcta, `validoDesde` si no es posterior a la del último cambio o está a más de un año vista, `formaJuridica` si un autónomo intenta pasar a sociedad o al revés (cambia el NIF: es otra empresa), y `datos` si no cambia nada. El NIF no se puede cambiar. Si la fecha ya ha llegado, los datos nuevos pasan a ser los vigentes; si es futura, se aplican al llegar (al iniciar sesión o en `/api/auth/me`). Diseño completo en `docs/fase3/administracion.md`.

### Proveedores

| Método | Ruta | Rol | Descripción |
| --- | --- | --- | --- |
| GET | `/api/proveedores?q=` | Todos | Lista y busca por nombre o NIF |
| GET | `/api/proveedores/{id}` | Todos | Detalle |
| GET | `/api/proveedores/nif/{nif}` | Todos | Busca por NIF (la app lo usa tras el OCR para autoasignar proveedor) |
| POST | `/api/proveedores` | Todos | Crea un proveedor |
| PUT | `/api/proveedores/{id}` | Todos | Edita |
| DELETE | `/api/proveedores/{id}` | Admin | Borra (sus documentos quedan sin proveedor) |

### Documentos

| Método | Ruta | Rol | Descripción |
| --- | --- | --- | --- |
| GET | `/api/documentos` | Todos | Lista con filtros: `tipo`, `proveedorId`, `estado`, `desde`, `hasta`, `importeMin`, `importeMax`, `q` (número) |
| GET | `/api/documentos/{id}` | Todos | Detalle con líneas, imágenes y albaranes vinculados |
| POST | `/api/documentos` | Todos | Crea un documento (el `uuid` lo genera el móvil) |
| PUT | `/api/documentos/{id}` | Propio / Admin | Edita los datos |
| PATCH | `/api/documentos/{id}/estado` | Admin | Cambia el estado: `{ "estado": "PAGADO" }` |
| DELETE | `/api/documentos/{id}` | Propio / Admin | Borrado lógico |

### Vinculación albarán-factura

| Método | Ruta | Rol | Descripción |
| --- | --- | --- | --- |
| PUT | `/api/documentos/{facturaId}/albaranes` | Admin | Vincula albaranes: `{ "albaranIds": [2, 3] }`. Devuelve si la suma cuadra con el total de la factura |
| DELETE | `/api/documentos/{facturaId}/albaranes/{albaranId}` | Admin | Desvincula un albarán |

### Ficheros (imágenes escaneadas y PDF)

| Método | Ruta | Rol | Descripción |
| --- | --- | --- | --- |
| POST | `/api/documentos/{id}/ficheros` | Propio / Admin | Sube un fichero como nueva página (`multipart/form-data`, campo `fichero`). Solo JPEG, PNG o PDF, comprobado por su contenido; máx. 10 MB. Un documento tiene varias páginas escaneadas o un único PDF (máx. 10 ficheros). 201 con `id`, `pagina`, `tipoMime`, `tamanoBytes` y `pdf` |
| GET | `/api/ficheros/{id}` | Todos | Descarga el fichero (se puede ver directamente: `Content-Disposition: inline`) |
| DELETE | `/api/ficheros/{id}` | Propio / Admin | Borra el fichero (204) |

Errores: **400** si está vacío o no es JPEG, PNG ni PDF; **413** si supera 10 MB; **409** si mezcla un PDF con páginas escaneadas o supera 10 ficheros; **404** si el fichero es de otra empresa.
Los ficheros se guardan en disco (`tufactuscan.ficheros.carpeta`, por defecto `./uploads`), en `empresa-<id>/<año>/<mes>/<uuid>-p<página>.<ext>`; en la base de datos solo van la ruta y los metadatos.

### Sincronización (app móvil sin conexión)

| Método | Ruta | Rol | Descripción |
| --- | --- | --- | --- |
| POST | `/api/sync/subir` | Todos | Envía en lote (máx. 100) los documentos creados, editados o borrados sin conexión. Cada elemento lleva `documento` (los mismos datos que al crear, con su `uuid`), `modificadoEn` (instante UTC), `eliminado` y, opcionalmente, `proveedorNif` y `proveedorNombre`. Responde siempre 200 con un resultado por documento |
| GET | `/api/sync/cambios?desde=<instante UTC>` | Todos | Documentos completos modificados desde esa fecha, `uuid` de los `eliminados`, todos los `proveedores` y `servidorAhora` (la fecha para la próxima vez). Sin `desde`, devuelve todo |

Resultados posibles de cada documento subido:

| Resultado | Significado | Qué hace la app |
| --- | --- | --- |
| `CREADO` / `ACTUALIZADO` / `ELIMINADO` | Guardado en el servidor | Deja de estar pendiente |
| `DESCARTADO` | El servidor tenía una versión más reciente (regla de negocio 3) | Descarga la versión del servidor con `cambios` |
| `RECHAZADO` | Datos no válidos o sin permiso; `mensaje` dice por qué | Sigue pendiente para que el usuario lo corrija |

### Informes y exportación

| Método | Ruta | Rol | Descripción |
| --- | --- | --- | --- |
| GET | `/api/informes/gasto?agrupar=proveedor\|mes&desde=&hasta=` | Admin | Gasto total agrupado |
| GET | `/api/exportar/documentos.csv` | Admin | Mismos filtros que el listado; descarga CSV (separador `;`, UTF-8 con BOM para que Excel muestre bien las tildes) |

## Ejemplo: crear un documento desde la app

```http
POST /api/documentos
Authorization: Bearer eyJhbGciOi...
Content-Type: application/json

{
  "uuid": "3b0c8e4a-9f1d-4c55-a7d2-1e6f0b9c2a77",
  "tipo": "FACTURA",
  "proveedorId": 3,
  "numero": "NE-00321",
  "fechaEmision": "2026-11-02",
  "baseImponible": 640.00,
  "cuotaIva": 134.40,
  "total": 774.40,
  "textoOcr": "NEUMATICOS EXPRESS S.L. CIF B33333333 ..."
}
```

Respuesta `201 Created` con el documento completo, su `id` y `estado: "PENDIENTE"`.

## Cómo encaja la sincronización

1. La app guarda cada escaneo en Room con un `uuid` y la marca «pendiente de subir». Sin conexión, también se consultan desde Room los documentos ya descargados.
2. Al recuperar la conexión, llama a `POST /api/sync/subir` con todo lo pendiente. Como el `uuid` es único, repetir el envío no duplica documentos. Un proveedor leído sin conexión se envía por su NIF y el servidor lo busca o lo da de alta.
3. Después sube los ficheros de cada documento (`POST /api/documentos/{id}/ficheros`).
4. Por último llama a `GET /api/sync/cambios?desde=<servidorAhora anterior>` y aplica en Room lo que han cambiado otros usuarios, incluidos los borrados.
5. Si un documento se cambió en los dos lados, gana la fecha de actualización más reciente. Un documento borrado en el servidor no se recupera desde el móvil.
