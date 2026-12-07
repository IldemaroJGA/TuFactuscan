# Fase 3 · Registro de clientes

| Dato | Valor |
| --- | --- |
| Fecha de la decisión | 06/12/2026 |
| Estado | Backend (paso 1) y pantalla de la app (paso 2) implementados. Actualizado el 07/12/2026: tipo de empresa, cargo, correo de la empresa y comprobación de las facturas |
| Requisitos | RF16, CU12, RNF09 y reglas de negocio 5 a 8 (`docs/fase1/01-requisitos.md`) |

## Objetivo

Permitir que un cliente nuevo (autónomo o pyme) se dé de alta solo desde la app.
Al registrarse se crean, en una sola transacción, **su empresa** y **su primer
usuario con rol ADMIN**, que después puede dar de alta a sus empleados.

Además, los datos de la empresa (identificador fiscal y domicilio fiscal) son
los que aparecen como **cliente** en las facturas que recibe. Por eso son los
datos más importantes del registro: la app los compara con cada factura que se
escanea (ver «Comprobación de las facturas»).

El modelo sigue el de un ERP profesional como Odoo (empresa, persona vinculada,
cargo, identificador fiscal y domicilio de facturación), adaptado a las formas
jurídicas españolas y con validaciones más estrictas.

## Datos que se piden

El formulario tiene dos secciones: **1. Responsable de la empresa** (todo
obligatorio) y **2. Datos de la empresa** («Deben coincidir con los datos de
cliente de tus facturas»). En tablet van en dos columnas; en móvil, una debajo
de otra.

| Bloque | Campo (JSON) | Obligatorio | Validación | Se guarda en |
| --- | --- | --- | --- | --- |
| Responsable | `formaJuridica` | Sí | `AUTONOMO`, `SL` o `SA` (botones de opción) | `empresa.forma_juridica` |
| | `cargo` | Sí | Uno de los cargos de ese tipo de empresa (tabla de abajo) | `usuario.cargo` |
| | `nombre` | Sí | 2–100 caracteres | `usuario.nombre` |
| | `apellidos` | Sí | 2–150 caracteres | `usuario.apellidos` |
| | `email` | Sí | Formato válido y **único**. Es el correo para iniciar sesión | `usuario.email` |
| | `password` | Sí | 8–100 caracteres, con letras y números | `usuario.password_hash` (BCrypt) |
| | `passwordConfirmacion` | Sí | Igual a `password` | No se guarda |
| Empresa | `razonSocial` | Sí | 2–150 caracteres | `empresa.nombre` |
| | `nombreComercial` | No | Máx. 150 caracteres | `empresa.nombre_comercial` |
| | `nif` | Sí | Válido (letra o dígito de control), **único** y propio del tipo de empresa: DNI/NIE (autónomo), CIF con B (S.L.) o con A (S.A.). Si no: «Introduzca un número de identificador válido» | `empresa.nif` |
| | `emailEmpresa` | Sí | Formato válido. Casilla «Es el mismo correo de registro» para copiar el de acceso | `empresa.email` |
| | `direccion` | Sí | Calle y número, máx. 255 | `empresa.direccion` |
| | `codigoPostal` | Sí | 5 cifras, de 01000 a 52999 | `empresa.codigo_postal` |
| | `municipio` | Sí | Máx. 100. La app sugiere los municipios de la lista oficial del INE mientras se escribe | `empresa.municipio` |
| | `provincia` | Sí | Máx. 100. Se rellena con la del municipio elegido (ver `municipios.md`) | `empresa.provincia` |
| | `telefono` | Sí | 9 cifras empezando por 6, 7, 8 o 9; `+34` opcional, sin espacios | `empresa.telefono` |
| Consentimiento | `aceptaPrivacidad` | Sí | Debe ser `true` | `usuario.privacidad_aceptada_en` y `privacidad_version` |

### Por qué estos datos

| Dato | Motivo |
| --- | --- |
| Nombre y apellidos por separado | Ordenar por apellido y dirigirse a la persona por su nombre |
| Razón social y nombre comercial | La razón social es el nombre legal (el que sale en las facturas); el comercial es el que reconoce el usuario y se muestra en la app |
| Código postal, municipio y provincia por separado | El domicilio fiscal completo es un dato obligatorio en las facturas. Separado se puede validar y, en el futuro, filtrar por zona |
| Aceptación de la privacidad con fecha y versión | El RGPD exige poder **demostrar** el consentimiento. Guardar la versión permite volver a pedirlo si la política cambia |
| Tipo de empresa | Decide qué identificador es válido y qué cargos son posibles. TuFactuScan se dirige a autónomos y pymes (S.L. y S.A.); otras formas (C.B., S.C., cooperativas) quedan para vías futuras |
| Cargo del responsable | Dato real de la empresa (quién la representa). Es **informativo**: los permisos en la app los da el rol (ADMIN o EMPLEADO) |
| Correo de la empresa aparte del de acceso | El de acceso es de la persona; el de la empresa es el que aparece en las facturas (y el de emisión en vías futuras). Se copian, no se enlazan: si la persona cambia su correo, el de la empresa no cambia |

### Cargos según el tipo de empresa

| Autónomo/a | Sociedad Limitada (S.L. / S.L.U.) | Sociedad Anónima (S.A.) |
| --- | --- | --- |
| Titular | Administrador/a único/a | Administrador/a |
| Apoderado/a o representante | Socio/a | Presidente/a |
| Gestoría o asesoría externa | Socio/a único/a (S.L.U.) | Gerente o director/a general |
| | Apoderado/a | Apoderado/a |
| | Gestoría o asesoría externa | Gestoría o asesoría externa |

Las mismas listas están en el backend (`empresa/FormaJuridica.java` y
`usuario/Cargo.java`) y en la app (`ui/registro/FormasJuridicas.kt`).

## Reglas de negocio

| Regla | Respuesta si no se cumple |
| --- | --- |
| Las dos contraseñas coinciden | 400 en el campo `passwordConfirmacion` |
| El identificador es válido y propio del tipo de empresa | 400 en el campo `nif`: «Introduzca un número de identificador válido» |
| El cargo es de ese tipo de empresa | 400 en el campo `cargo` |
| Una empresa por NIF | 409: «Esta empresa ya está registrada. Pide acceso a su administrador» |
| El correo no está usado por otra cuenta | 409 |
| Se acepta la política de privacidad | 400 en el campo `aceptaPrivacidad` |
| El NIF de un proveedor no puede ser el de la propia empresa | 400 al crear o editar el proveedor |
| El NIF de un proveedor, si se indica, debe ser válido | 400 al crear o editar el proveedor |

Las reglas se comprueban en el **backend**, que es quien decide. La app hace las
mismas comprobaciones antes de enviar, para avisar al momento.

## Comprobación de las facturas (regla de negocio 6)

En una factura recibida, la empresa del usuario es el **cliente**. En la
pantalla de revisión, la tarjeta **«Cliente de la factura»** compara el texto
leído por el OCR con los datos de la empresa guardados en la sesión:

| Comprobación | Si coincide | Si no coincide |
| --- | --- | --- |
| El NIF de la empresa aparece en el documento | ✓ «Factura a nombre de tu empresa» | ⚠ «El NIF de tu empresa no aparece en este documento» |
| El código postal y el municipio aparecen en el documento | ✓ «Domicilio fiscal correcto» | ⚠ «El domicilio fiscal de tu empresa no aparece en este documento» |

- La calle no se compara: se escribe de muchas formas («C/ Mayor, 12», «Calle Mayor nº 12») y daría falsos avisos.
- El NIF de la empresa **nunca se propone como NIF del proveedor** ni aparece entre los NIF que se pueden elegir. Si se escribe a mano, el campo se marca en rojo.
- **Quien escanea verifica:** con avisos, al pulsar Guardar se pide confirmación («¿Has comprobado el documento y quieres guardarlo igualmente?»). No se bloquea, porque a veces el OCR no lee bien el NIF del cliente aunque la factura sea correcta.

## Implementación (paso 2: app)

| Pieza | Archivo |
| --- | --- |
| Pantalla de registro (dos secciones) | `ui/registro/RegistroScreen.kt` |
| Validación y envío | `ui/registro/RegistroViewModel.kt` |
| Tipos de empresa, cargos y regla del identificador | `ui/registro/FormasJuridicas.kt` |
| Resumen provisional de la política de privacidad | `ui/registro/TextoPrivacidad.kt` |
| Sugerencias de municipio (lista del INE dentro de la app) | `data/local/Municipios.kt` y `assets/municipios.csv` |
| Registro y sesión con los datos de la empresa | `data/repositorio/AuthRepository.kt`, `data/sesion/` |
| Tarjeta «Cliente de la factura» y confirmación | `ui/revision/RevisionViewModel.kt` y `RevisionScreen.kt` |

## Implementación (paso 1: backend)

| Pieza | Archivo |
| --- | --- |
| Endpoint público `POST /api/auth/registro` (201 + token) | `auth/AuthController.java` |
| Lógica y reglas, en una transacción | `auth/AuthService.java` (`registrar`) |
| Datos de entrada y validaciones de formato | `auth/dto/RegistroRequest.java` |
| Validación de DNI, NIE y CIF | `comun/validacion/ValidadorNif.java` |
| Error 400 de reglas de negocio por campo | `comun/error/DatosInvalidosException.java` y `ManejadorErrores.java` |
| Ruta pública | `comun/seguridad/SeguridadConfig.java` |
| Columnas nuevas | `database/01_schema.sql` (`empresa` y `usuario`). Tipo de empresa y cargo: `database/04_forma_juridica_cargo.sql` para una base de datos ya creada |
| Tipos de empresa y cargos | `empresa/FormaJuridica.java` y `usuario/Cargo.java` |
| NIF de la empresa en la sesión (`empresaNif`) | `usuario/dto/UsuarioResponse.java` |
| Pruebas automáticas | `backend/pruebas/prueba-registro.ps1` |

Los NIF de los datos de prueba se han corregido para que tengan el dígito de
control válido (incidencia INC-08 del registro de pruebas).

## Pendiente

| Tema | Cuándo |
| --- | --- |
| **Texto de la política de privacidad y uso de datos conforme al RGPD y la LOPDGDD** | Al terminar todas las reglas de negocio y de uso de la app. Mientras tanto la versión aceptada es la «1.0» (`AuthService.VERSION_PRIVACIDAD`) |
| Verificación del correo electrónico con un enlace | Vías futuras (necesita un servidor de correo) |
| **TuFactuScan como microservicio por suscripción** (planes, pagos, alta y baja de la suscripción) | Vías futuras |
| Inicio de sesión con Google y SSO corporativo (Microsoft Entra ID, Google Workspace) con OpenID Connect | Vías futuras (planes profesional y empresa de la suscripción) |
| Otras formas jurídicas (C.B., S.C., cooperativas) | Vías futuras |
| Emisión de facturas con los datos de la empresa como emisor | Vías futuras |
