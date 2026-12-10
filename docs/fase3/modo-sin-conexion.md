# Fase 3 · Modo sin conexión (RF11)

## Requisito

> Si no hay conexión, los documentos se guardan en LOCAL y se envían al recuperarla.
> Las consultas funcionan de la misma manera hasta que se conecte de nuevo.

## Idea principal: «offline first»

La app **siempre lee y escribe en una base de datos local** (Room, SQLite dentro del móvil). El servidor solo se usa para **sincronizar** en segundo plano. Así la app funciona igual con conexión y sin ella; lo único que cambia es si un documento ya ha llegado al servidor o está esperando.

```
 Pantallas ──lee/escribe──► ROOM (copia local)  ◄──sincroniza──►  Servidor Java (Spring Boot)
     ▲                          │                    (cuando hay red)
     └──── se actualizan solas ─┘ (Flow)
```

Se hace en dos partes:

| Parte | Contenido | Estado |
| --- | --- | --- |
| **A3.2a** | Copia local, consultas sin conexión, guardar el documento escaneado en el móvil, descarga de cambios del servidor | Hecha |
| **A3.2b** | Envío automático de los pendientes (datos y ficheros) al recuperar la conexión con WorkManager, reintentos ante 429, vuelta al login ante 401 | Hecha |

## Base de datos local (Room)

Código en `android/app/src/main/java/com/tufactuscan/app/data/local/`.

| Tabla | Contenido | Campos clave |
| --- | --- | --- |
| `documento` | Copia de cada factura o albarán | `uuid` (lo genera el móvil; es la identidad del documento), `idServidor` (vacío hasta que se envía), datos de la factura, `modificadoEn`, `eliminado`, **`estadoSync`**, `mensajeSync` |
| `linea` | Líneas de cada documento | `documentoUuid` (se borran con el documento) |
| `fichero` | Fotos escaneadas y PDF | `rutaLocal` (memoria interna de la app), `idServidor`, `subido` |
| `proveedor` | Proveedores de la empresa | `nif` (para identificar el proveedor sin conexión) |
| `metadato` | Datos de la propia copia | `ultimaDescarga` (hora del servidor), `dueno` (correo del usuario) |

`estadoSync` vale `SINCRONIZADO` (igual que en el servidor), `PENDIENTE` (guardado en el móvil, sin enviar) o `ERROR` (el servidor lo rechazó; el motivo va en `mensajeSync`).

Los importes se guardan como texto (`"605.00"`) y se leen como `BigDecimal`: SQLite los guardaría como número decimal (`Double`) y se podrían perder céntimos.

## Flujos

### Guardar un documento escaneado (con o sin conexión)

1. Escanear o subir un PDF → revisar los datos del OCR → **Guardar**.
2. Se valida el formulario. Las páginas o el PDF se copian a la memoria interna de la app (`files/documentos/<uuid>/`), porque las imágenes temporales del escáner las puede borrar Android.
3. El documento se guarda en Room con `estadoSync = PENDIENTE`.
4. La app vuelve al listado, donde el documento aparece al momento con la etiqueta **«Sin enviar»**, y se muestra el aviso «Documento guardado en el dispositivo. Pendiente de enviar al servidor».

### Consultar

El listado, los filtros (facturas, albaranes, pendientes), la búsqueda (por número o proveedor) y el detalle leen de Room. Las consultas devuelven `Flow`: cuando la copia cambia, la pantalla se actualiza sola.

### Enviar al servidor (sincronización)

Código en `android/app/src/main/java/com/tufactuscan/app/data/sync/`.

**Cuándo:** al guardar un documento y al abrir la app se programa una tarea de **WorkManager** (`ProgramadorSync`) con la restricción «hay red». Android la ejecuta en cuanto hay conexión, **aunque la app esté cerrada**. El botón ⟳ del listado sincroniza en el momento.

**Qué hace `Sincronizador`, en este orden** (un `Mutex` evita que la tarea automática y el botón se pisen):

1. **Datos.** Envía los documentos `PENDIENTE` a `POST /api/sync/subir` en lotes de hasta 100. Para cada uno, el servidor responde:

   | Respuesta | Qué hace el móvil |
   | --- | --- |
   | `CREADO` / `ACTUALIZADO` | Pasa a `SINCRONIZADO` y guarda su id del servidor |
   | `DESCARTADO` | El servidor tenía una versión más reciente: pasa a `SINCRONIZADO` y la versión buena llega en el paso 3 |
   | `RECHAZADO` | Pasa a `ERROR` («Error al enviar») con el motivo, que se ve en el detalle |

2. **Ficheros.** Sube las páginas o el PDF de los documentos que ya tienen id a `POST /api/documentos/{id}/ficheros`, uno a uno. Cada fichero se marca como subido al terminar, así un corte de red no obliga a repetir los ya subidos.
3. **Descarga** de los cambios de otros usuarios (siguiente apartado).

**Si algo falla:**

| Error | Qué pasa |
| --- | --- |
| Sin red, servidor caído (5xx) o **429** (límite de peticiones) | Error temporal: WorkManager lo reintenta más tarde, cada vez esperando más (30 s, 1 min, 2 min…) |
| **401** (token caducado o usuario desactivado) | Vuelve al login **sin borrar** los pendientes |
| Otro error del servidor con un fichero (p. ej. 409) | El documento queda en «Error al enviar» con el motivo |

En el listado se ven el aviso «Sin conexión» (cuando el dispositivo no tiene red), «Enviando N documento(s)…» y, al terminar, «N documento(s) enviado(s) al servidor».

### Corregir o descartar un documento rechazado

Un documento que el servidor rechaza queda en «Error al enviar» y no se reenvía solo (se rechazaría otra vez). En su detalle aparecen, bajo el motivo del rechazo:

| Botón | Qué hace |
| --- | --- |
| **Corregir y reenviar** | Abre la pantalla de revisión en modo «Corregir documento» con sus datos y sus páginas o su PDF ya guardados (no se repite el OCR) y el campo erróneo marcado en rojo. Al guardar, el documento se actualiza (mismo `uuid`), vuelve a `PENDIENTE` y se programa el envío |
| **Descartar** | Pide confirmación y borra el documento del dispositivo con sus ficheros. Solo es posible si aún no está en el servidor |

Ejemplo real de las pruebas: una factura guardada sin conexión con el NIF de la propia empresa como proveedor; el servidor la rechaza (regla del NIF del cliente) y se corrige eligiendo el NIF del proveedor.

### Ver el documento original

El detalle muestra la tarjeta **«Documento original»** con las páginas escaneadas o el PDF, a todo el ancho. Si el fichero está en el dispositivo se ve al momento, también sin conexión; si solo está en el servidor (documentos de otros usuarios), se descarga una vez con `GET /api/ficheros/{id}` y se guarda en `files/documentos/<uuid>/` para verlo después sin conexión.

### Descargar cambios del servidor

Al abrir la app y con el botón ⟳ del listado (después de enviar lo pendiente) se llama a `GET /api/sync/cambios?desde=<ultimaDescarga>`. La primera vez se descarga todo. Los cambios se aplican en una sola transacción:

- Documentos nuevos o cambiados: se guardan con sus líneas y ficheros.
- Documentos borrados en el servidor: se quitan del móvil.
- Proveedores: se sustituye la lista.
- **Un documento con cambios sin enviar no se sobrescribe**: primero se enviará y el servidor decidirá cuál es más reciente («gana la última modificación», ya implementado en el backend).
- Los ficheros que el móvil aún no ha subido se conservan aunque el documento llegue del servidor.

Si no hay conexión, el listado muestra «No se ha podido actualizar. Se muestran los datos guardados en el dispositivo» y se sigue trabajando.

### Cambiar el estado (solo admin)

Necesita conexión: se hace en el servidor y el resultado se copia en Room. Un documento que aún no se ha enviado no tiene id en el servidor, así que su selector de estado no se muestra.

### Cerrar sesión y privacidad

| Situación | Qué pasa con la copia local |
| --- | --- |
| El usuario pulsa **Salir** | Se borran la base de datos local y los ficheros. Si hay documentos sin enviar, se pide confirmación antes |
| El token caduca o el usuario se desactiva (401) | Solo se quita la sesión. Si el **mismo** usuario vuelve a entrar, recupera sus pendientes |
| Entra **otro** usuario en el mismo móvil | Se borra la copia anterior (`dueno` distinto): nunca se ven datos de otra persona ni de otra empresa (RGPD) |

## Decisiones

| Decisión | Motivo |
| --- | --- |
| Cambiar el estado y gestionar usuarios y proveedores solo con conexión | Son tareas de administración, poco frecuentes sin red; así se evitan conflictos |
| El `uuid` lo genera el móvil | El documento tiene identidad antes de llegar al servidor y reenviarlo no crea duplicados |
| Lotes de hasta 100 documentos por envío (parte A3.2b) | Límite del servidor; con 250 pendientes se harían 3 envíos seguidos |
