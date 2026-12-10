# Fase 3 · Administración: usuarios, datos de la empresa, proveedores y contraseña

| Dato | Valor |
| --- | --- |
| Fecha de la decisión | 07/12/2026 |
| Estado | Backend implementado y probado (`prueba-empresa.ps1`: 27 OK). Pantallas de la app implementadas, pendientes de prueba manual |
| Relacionado | `docs/fase3/registro-clientes.md` (datos de la empresa en el registro), `docs/fase1/02-api-rest.md` (rutas) |

## Objetivo

Que el cliente gestione su cuenta desde la app sin ayuda:

- El **administrador** da de alta a sus empleados, los desactiva y mantiene los **datos de la empresa**.
- **Todos** consultan y mantienen los **proveedores** y cambian **su contraseña**.

Los datos fiscales de la empresa (NIF, razón social y domicilio fiscal) son los
que figuran como **cliente** en las facturas que recibe, y la app los compara
con cada documento escaneado. Por eso **no se pueden cambiar como un dato
cualquiera**: tienen un trámite protegido y un historial con fechas.

## Acceso: el menú del usuario

Al tocar el **círculo con las iniciales** (arriba a la derecha) se abre un menú
con el nombre y el rol. El icono de salir sigue a su lado.

| Opción | Quién la ve | Necesita conexión |
| --- | --- | --- |
| Usuarios | Solo administrador | Sí |
| Datos de la empresa | Solo administrador | Sí |
| Proveedores | Todos | Solo para hacer cambios (la lista funciona sin conexión) |
| Cambiar contraseña | Todos | Sí |

El backend aplica los mismos permisos: un empleado que llamara a esas rutas
recibiría 403 (queda en `seguridad.log` como `ACCESO_DENEGADO`).

Cada pantalla entra **deslizándose** por encima de los documentos, con la misma
animación que el detalle (450 ms, curva `CubicBezierEasing(0.22, 0.9, 0.25, 1)`),
la flecha «← Documentos» y el gesto de arrastrar a la derecha para volver. La
animación se ha sacado a `ui/comun/NavegacionDeslizante.kt` para reutilizarla.
Usuarios y Proveedores tienen lista y ficha: en **tablet horizontal**, en dos
columnas; en **tablet vertical y móvil**, la ficha se desliza sobre la lista
(componente `ListaDetalle`).

## Usuarios (solo administrador)

- Lista con el rol (Admin o Empleado) y quién está **desactivado**. El propio usuario aparece marcado «(tú)».
- **Nuevo empleado:** nombre, apellidos (opcional), correo, contraseña inicial (mínimo 8 caracteres, con una letra y un número) y rol.
- **Editar:** nombre, apellidos y rol. El correo no se cambia: es con el que inicia sesión.
- **Desactivar** (con confirmación) y **reactivar**. Desactivar no borra: los documentos siguen a su nombre. El corte es **inmediato**, también si tiene la sesión abierta (ver «Corte inmediato del usuario desactivado» en el registro de pruebas).
- **Regla:** el administrador no puede quitarse su rol ni desactivarse, para que la empresa nunca se quede sin administrador. En su propia ficha esas opciones aparecen bloqueadas, y el backend también lo impide (409).

## Proveedores (todos)

- Lista y buscador por nombre o NIF sobre la **copia del móvil** (Room): funciona sin conexión. Al abrir la pantalla se actualiza desde el servidor.
- **Crear y editar:** nombre (obligatorio), NIF, correo, teléfono y dirección. El NIF debe ser válido (letra o dígito de control) y **no puede ser el de la propia empresa**, que en las facturas es el cliente. Son las mismas reglas que la revisión de documentos y el backend.
- **Borrar:** solo el administrador, con confirmación. Sus documentos quedan sin proveedor.
- Cada cambio se guarda en el servidor y en la copia del móvil, así la lista se actualiza al momento.

## Cambiar contraseña (todos)

Contraseña actual, nueva y repetirla. Se pide la actual para que nadie pueda
cambiarla con una sesión ajena abierta. La nueva debe ser distinta de la actual
y cumplir las mismas reglas que el registro. Queda en `seguridad.log` como `CAMBIO_PASSWORD`.

## Datos de la empresa (solo administrador)

Dos niveles de protección:

| Datos | Cómo se cambian | Por qué |
| --- | --- | --- |
| NIF | **Nunca** desde la app | Si cambia el NIF, legalmente es otra empresa: se registra de nuevo |
| Razón social, tipo de empresa y domicilio fiscal | Solo con el **trámite protegido** | Son los datos con los que se comprueba cada factura; un error rompería la comprobación |
| Nombre comercial, correo y teléfono | Directamente | No afectan a la comprobación de las facturas |

La pantalla muestra los datos fiscales **bloqueados** (con un candado), el
contacto editable y el **historial de cambios fiscales**.

### Trámite protegido «Cambiar datos fiscales»

Evita que un administrador cambie estos datos por error o «porque sí»:

1. **Fuera del camino habitual:** los datos fiscales nunca están en modo edición; hay que abrir el trámite a propósito.
2. **Datos nuevos:** razón social, tipo de empresa y domicilio fiscal, con las mismas sugerencias de municipios del INE que el registro (la provincia sale del municipio).
3. **Fecha «Válido desde»:** las facturas con esa fecha o posterior se comprobarán con los datos nuevos, y las anteriores, con los de antes. Debe ser **posterior a la del último cambio** (no se reescribe el pasado ya registrado) y como mucho **un año** vista.
4. **Motivo obligatorio** (entre 5 y 255 caracteres).
5. **Confirmación:** se ve qué cambia (antes tachado y después), se escribe la **contraseña** (la comprueba el servidor) y se marca «He comprobado que los datos coinciden con la escritura o el censo de Hacienda».
6. **Registro:** queda una versión nueva en el historial con quién, cuándo, desde qué fecha y por qué, y una línea `CAMBIO_FISCAL` en `seguridad.log` (o `CAMBIO_FISCAL_FALLO` si la contraseña no es correcta).

**Tipo de empresa:**

- **Autónomo ↔ sociedad:** no se permite. Es otra persona fiscal con otro NIF, así que es otra empresa y se registra de nuevo.
- **S.L. ↔ S.A.:** sí se permite. Es una transformación de la sociedad, que mantiene su personalidad jurídica y su NIF ([vLex: transformación de sociedad limitada en anónima](https://vlex.es/vid/oacute-sociedad-limitada-66980417)). La regla de la letra del CIF (B para S.L., A para S.A.) solo se aplica en el registro.

### Modelo de datos: historial fiscal

Tabla nueva `empresa_datos_fiscales` (`database/01_schema.sql`; migración para bases existentes: `database/05_empresa_datos_fiscales.sql`):

| Columna | Contenido |
| --- | --- |
| `empresa_id` | Empresa (FK, `ON DELETE CASCADE`) |
| `nombre`, `forma_juridica` | Razón social y tipo de empresa en esta versión |
| `direccion`, `codigo_postal`, `municipio`, `provincia` | Domicilio fiscal en esta versión |
| `valido_desde` | Desde qué fecha valen estos datos. Única por empresa (`uq_fiscal_empresa_fecha`) |
| `motivo` | Por qué se cambió («Alta de la empresa» en la primera) |
| `usuario_id` | Quién hizo el cambio (`NULL` en las versiones creadas automáticamente) |
| `creado_en` | Cuándo se registró |

- Las versiones **no se modifican ni se borran**: son el historial.
- La tabla `empresa` sigue guardando los **datos vigentes**, así el resto del código no cambia.
- El NIF no está en el historial porque no cambia nunca.
- El **registro** crea la versión 1. Las empresas que ya existían (y las de los datos de prueba) reciben su versión 1 automáticamente la primera vez que se consultan.
- Un cambio con **fecha futura** no toca la tabla `empresa` hasta que llega su fecha. Entonces se aplica solo, al iniciar sesión o en `/api/auth/me`, sin necesidad de un proceso programado.

### Comprobación de las facturas con el historial

La app descarga el historial al iniciar sesión (`GET /api/empresa/datos-fiscales`,
que pueden usar todos los usuarios) y lo guarda en la sesión, así funciona sin conexión.

Al revisar un documento, el domicilio con el que se compara es el **vigente en
la fecha de la factura**: la versión con la fecha «válido desde» más reciente
que no pasa de esa fecha. Si se cambia la fecha en el formulario, la
comprobación se repite.

**Ejemplo:** la empresa se traslada el 01/01/2027. Una factura del 15/12/2026,
escaneada en febrero, se compara con el domicilio antiguo y no da un aviso falso.

El historial se descarga en un endpoint propio y no dentro de `/api/auth/me`
porque `/me` devuelve el mismo objeto (`UsuarioResponse`) que la lista de
usuarios. Así no se repite el historial en cada usuario de la lista ni en cada
edición, y la app puede refrescarlo por separado.

## Comparación con Odoo

En Odoo (la aplicación de referencia), el administrador edita los datos de la
empresa directamente en *Ajustes › Usuarios y compañías › Compañías*: nombre,
dirección y NIF, sin motivo, sin contraseña y sin fecha de efecto
([documentación de Odoo](https://www.odoo.com/documentation/19.0/applications/general/companies/multi_company.html)).
Solo bloquea cambiar la localización fiscal (el país) cuando ya hay asientos
contables, y en ese caso hay que crear una empresa nueva
([foro de Odoo](https://www.odoo.com/forum/help-1/switch-coa-in-running-company-266624)).

Esa edición libre le causa a Odoo el problema que TuFactuScan quiere evitar.
Usuarios de su foro explican que, al cambiar una dirección de facturación,
**las facturas antiguas pasan a mostrar la dirección nueva**, y que eso no
cumple la ley alemana ([foro de Odoo, direcciones en facturas antiguas](https://www.odoo.com/fi_FI/forum/apua-1/old-invoices-change-address-192391),
[foro de Odoo, dirección fija en la factura](https://www.odoo.com/es/forum/ayuda-1/how-to-have-a-fix-adress-in-invoice-odoo-12-ce-149676)).
Los apaños que proponen son crear una dirección nueva y archivar la antigua, o
congelar el PDF de la factura.

| | Odoo | TuFactuScan |
| --- | --- | --- |
| Cambiar razón social, tipo de empresa o domicilio fiscal | Edición libre del administrador | Trámite protegido: motivo, contraseña, confirmación y fecha «válido desde» |
| Historial de cambios | No (las facturas antiguas cambian con los datos nuevos) | Sí, con versiones y fechas de efecto |
| Comprobación de documentos antiguos | — | Con los datos vigentes en su fecha |
| Cambio de NIF | Editable | Bloqueado: es otra empresa |
| Cambio de país o localización fiscal | Bloqueado si hay asientos | No aplica (solo España) |

**Por qué TuFactuScan es más estricto:** en Odoo, los datos de la empresa se
usan para imprimir sus propias facturas. En TuFactuScan son la base de la
**comprobación del cliente**, que es la función principal de la app, así que un
cambio por error tiene más impacto. El historial con fechas resuelve de forma
ordenada lo que en Odoo se resuelve con apaños.

## Rutas del backend

| Método | Ruta | Rol |
| --- | --- | --- |
| GET | `/api/empresa` | Admin |
| PUT | `/api/empresa/contacto` | Admin |
| POST | `/api/empresa/datos-fiscales` | Admin (trámite protegido) |
| GET | `/api/empresa/datos-fiscales` | Todos |

Las de usuarios y proveedores ya existían (`docs/fase1/02-api-rest.md`).

## Archivos

- **Backend:**
  - `empresa/`: `EmpresaDatosFiscales`, `EmpresaDatosFiscalesRepository`, `EmpresaService` y `EmpresaController`
  - `empresa/dto/`: `EmpresaResponse`, `DatosFiscalesResponse`, `ContactoRequest` y `CambioFiscalRequest`
  - Cambios en `AuthService` (versión 1 y datos al día) y `RegistroSeguridad`
- **App:**
  - `ui/admin/` (pantallas, ViewModels y `ComponentesAdmin`)
  - `ui/comun/NavegacionDeslizante.kt`
  - `data/repositorio/UsuarioRepository.kt` y `EmpresaRepository.kt`
  - `data/remote/dto/AdminDtos.kt`
  - Cambios en `ProveedorRepository`, `ProveedorDao`, `Sesion`, `SesionRepository`, `AuthRepository`, `RevisionViewModel` (comprobación por fecha), `DocumentosScreen` (menú), `AppContainer` y `MainActivity`
- **Pruebas:** `backend/pruebas/prueba-empresa.ps1`. Resultados en `docs/pruebas/registro-pruebas.md` (EMP-01 a EMP-27).

## Limitaciones y vías futuras

- **Corregir un error del alta:** como «válido desde» debe ser posterior al último cambio, un error al escribir el domicilio en el registro solo se puede corregir con efecto desde el día siguiente. Una vía futura es un trámite de «corrección» que sustituya la versión, con su propio registro.
- **Cambios en el móvil de los empleados:** su historial se actualiza al iniciar sesión (el token caduca a las 8 horas). El del administrador se actualiza al momento.
- **Verificar el certificado censal:** se podría pedir el certificado de situación censal de la AEAT en el trámite y compararlo con el OCR. Su autenticidad solo se comprueba con el CSV en la sede de la AEAT, que no ofrece una API pública, así que haría falta un soporte que lo revise.
- **Cancelar un cambio programado** antes de su fecha: hoy no se puede; habría que registrar otro cambio posterior.
